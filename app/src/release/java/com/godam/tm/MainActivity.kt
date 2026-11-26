package com.godam.tm
import android.app.Activity
import android.os.Bundle
import android.widget.TextView

/** No demo data or live services in the M1 release variant. */
class MainActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(TextView(this).apply { text = "실서비스 연결 준비 중 · M1 검증은 debug 빌드를 사용하세요." })
    }
}
