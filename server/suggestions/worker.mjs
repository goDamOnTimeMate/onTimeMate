const MAX_REQUEST_BYTES = 16384;
const MAX_MESSAGE_LENGTH = 2000;
const SUBMISSIONS_PER_MINUTE = 30;
const REQUEST_ID = /^[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/;

function json(body, status, headers = {}) {
    return Response.json(body, { status, headers: { "Cache-Control": "no-store", ...headers } });
}

async function readSubmission(request) {
    if (!request.body) return { status: 400 };
    const reader = request.body.getReader();
    const bytes = new Uint8Array(MAX_REQUEST_BYTES);
    let received = 0;
    try {
        while (true) {
            const { value, done } = await reader.read();
            if (done) break;
            if (received + value.byteLength > MAX_REQUEST_BYTES) {
                await reader.cancel();
                return { status: 413 };
            }
            bytes.set(value, received);
            received += value.byteLength;
        }
        const value = JSON.parse(new TextDecoder("utf-8", { fatal: true }).decode(bytes.subarray(0, received)));
        const id = value?.id;
        const message = typeof value?.message === "string" ? value.message.trim() : "";
        if (typeof id !== "string" || !REQUEST_ID.test(id) || !message || message.length > MAX_MESSAGE_LENGTH) {
            return { status: 400 };
        }
        return { id, message };
    } catch {
        return { status: 400 };
    } finally {
        reader.releaseLock();
    }
}

export default {
    async fetch(request, env) {
        const url = new URL(request.url);
        if (url.protocol !== "https:") return json({ error: "https_required" }, 426);
        if (url.pathname !== "/v1/suggestions" || url.search) return json({ error: "not_found" }, 404);
        if (request.method !== "POST") return json({ error: "method_not_allowed" }, 405, { Allow: "POST" });
        const contentType = request.headers.get("Content-Type")?.split(";")[0].trim().toLowerCase();
        if (contentType !== "application/json") return json({ error: "unsupported_content_type" }, 415);
        if (Number(request.headers.get("Content-Length")) > MAX_REQUEST_BYTES) {
            return json({ error: "request_too_large" }, 413);
        }
        const submission = await readSubmission(request);
        if (submission.status === 413) return json({ error: "request_too_large" }, 413);
        if (submission.status) return json({ error: "invalid_submission" }, 400);

        const { id, message } = submission;
        try {
            // 읽기와 삽입을 같은 문장으로 실행해 동시 요청에서도 한도를 지킨다.
            const result = await env.SUGGESTIONS.prepare(
                "INSERT INTO suggestions (request_id, message) SELECT ?1, ?2 " +
                "WHERE (SELECT COUNT(*) FROM suggestions WHERE received_at > unixepoch() - 60) < ?3 " +
                "ON CONFLICT(request_id) DO NOTHING",
            ).bind(id, message, SUBMISSIONS_PER_MINUTE).run();
            if (result.meta.changes === 1) return json({ id }, 201);

            const previous = await env.SUGGESTIONS.prepare(
                "SELECT message FROM suggestions WHERE request_id = ?1",
            ).bind(id).first();
            if (previous?.message === message) return json({ id }, 200);
            if (previous) return json({ error: "submission_id_conflict" }, 409);
            return json({ error: "rate_limited" }, 429, { "Retry-After": "60" });
        } catch {
            return json({ error: "storage_unavailable" }, 503);
        }
    },
};
