import assert from "node:assert/strict";
import { randomUUID } from "node:crypto";
import { readFileSync } from "node:fs";
import { DatabaseSync } from "node:sqlite";
import test from "node:test";
import worker from "../worker.mjs";

const endpoint = "https://suggestions.example/v1/suggestions";
const migration = readFileSync(new URL("../migrations/0001_suggestions.sql", import.meta.url), "utf-8");

function inbox(t) {
    const database = new DatabaseSync(":memory:");
    t.after(() => database.close());
    database.exec(migration);
    const env = {
        SUGGESTIONS: {
            prepare(sql) {
                const statement = database.prepare(sql);
                return {
                    bind(...values) {
                        // D1의 바인딩과 결과 형태를 맞추고 쿼리는 실제 SQLite에서 실행한다.
                        const bindings = Object.fromEntries(values.map((value, index) => [(index + 1).toString(), value]));
                        return {
                            async run() {
                                return { meta: { changes: statement.run(bindings).changes } };
                            },
                            async first() {
                                return statement.get(bindings) ?? null;
                            },
                        };
                    },
                };
            },
        },
    };
    return { env, database };
}

function submit(env, body, url = endpoint) {
    return worker.fetch(new Request(url, {
        method: "POST",
        body: JSON.stringify(body),
        headers: { "Content-Type": "application/json; charset=UTF-8" },
    }), env);
}

test("회신 유실로 같은 ID를 다시 보내도 한 건만 저장한다", async (t) => {
    const { env, database } = inbox(t);
    const feedback = { id: randomUUID(), message: "준비물 표시 개선" };
    for (const status of [201, 200]) {
        const response = await submit(env, feedback);
        assert.equal(response.status, status);
        assert.deepEqual(await response.json(), { id: feedback.id });
    }
    assert.equal((await submit(env, { ...feedback, message: "다른 내용" })).status, 409);
    assert.deepEqual(
        database.prepare("SELECT message FROM suggestions").all().map(row => row.message),
        [feedback.message],
    );
});

test("동시 쓰기 한도를 적용하며 이미 접수한 ID의 재시도를 확인해 준다", async (t) => {
    const { env, database } = inbox(t);
    const feedback = Array.from({ length: 36 }, () => ({ id: randomUUID(), message: "테스트" }));
    const responses = await Promise.all(feedback.map(message => submit(env, message)));
    assert.equal(responses.filter(response => response.status === 201).length, 30);
    assert.equal(responses.filter(response => response.status === 429).length, 6);
    assert.equal(database.prepare("SELECT COUNT(*) AS total FROM suggestions").get().total, 30);
    const saved = feedback[responses.findIndex(response => response.status === 201)];
    assert.equal((await submit(env, saved)).status, 200);
});

test("HTTPS, 요청 크기, 형식을 확인하고 공개 읽기를 거부한다", async (t) => {
    const { env, database } = inbox(t);
    assert.equal((await worker.fetch(new Request(endpoint), env)).status, 405);
    assert.equal((await submit(env, { id: randomUUID(), message: "건의" }, endpoint.replace("https:", "http:"))).status, 426);
    assert.equal((await submit(env, { id: randomUUID(), message: " " })).status, 400);
    assert.equal((await submit(env, { id: randomUUID(), message: "가".repeat(2001) })).status, 400);
    assert.equal((await submit(env, { id: randomUUID(), message: "가".repeat(6000) })).status, 413);
    assert.equal((await worker.fetch(new Request(endpoint, { method: "POST", body: "문자열" }), env)).status, 415);
    assert.equal(database.prepare("SELECT COUNT(*) AS total FROM suggestions").get().total, 0);
});

test("저장소 장애 응답에 요청 내용이나 내부 정보를 넣지 않는다", async () => {
    const response = await submit({}, { id: randomUUID(), message: "건의 내용" });
    assert.equal(response.status, 503);
    assert.deepEqual(await response.json(), { error: "storage_unavailable" });
});
