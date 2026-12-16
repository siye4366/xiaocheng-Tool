package com.xiaocheng.app.net

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.IOException
import java.net.InetSocketAddress
import java.util.Base64
import java.util.concurrent.TimeUnit
import javax.net.ssl.SSLSocketFactory

/** 不依赖后端的反馈通道：QQ 邮箱 SMTP / GitHub Issues。 */
class FeedbackSender {
    private val http = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    private val jsonMedia = "application/json; charset=utf-8".toMediaType()

    // 接收反馈的邮箱，避免在界面和源码里直接出现明文。
    private fun feedbackRecipient(): String =
        String(Base64.getDecoder().decode("MjY4NTMzOTUxOUBxcS5jb20="), Charsets.UTF_8)

    suspend fun verifyQq(email: String, authCode: String) = withContext(Dispatchers.IO) {
        smtp(email, authCode, null)
    }

    suspend fun sendQq(email: String, authCode: String, subject: String, body: String) =
        withContext(Dispatchers.IO) {
            smtp(email, authCode, subject to body)
        }

    private fun smtp(email: String, authCode: String, mail: Pair<String, String>?) {
        val socket = (SSLSocketFactory.getDefault() as SSLSocketFactory)
            .createSocket() as javax.net.ssl.SSLSocket
        try {
            socket.connect(InetSocketAddress("smtp.qq.com", 465), 15000)
            socket.soTimeout = 20000
            socket.startHandshake()
            val input = socket.getInputStream().bufferedReader(Charsets.UTF_8)
            val output = socket.getOutputStream().bufferedWriter(Charsets.UTF_8)

            fun read(): String {
                var line: String
                do {
                    line = input.readLine() ?: throw IOException("SMTP 连接已断开")
                } while (line.length >= 4 && line[3] == '-')
                return line
            }
            fun cmd(value: String) {
                output.write(value + "\r\n")
                output.flush()
            }
            fun expect(prefix: String) {
                val line = read()
                if (!line.startsWith(prefix)) throw IOException(line)
            }
            expect("220")
            cmd("EHLO xiaocheng")
            expect("250")
            cmd("AUTH LOGIN")
            expect("334")
            cmd(Base64.getEncoder().encodeToString(email.toByteArray(Charsets.UTF_8)))
            expect("334")
            cmd(Base64.getEncoder().encodeToString(authCode.toByteArray(Charsets.UTF_8)))
            expect("235")

            if (mail != null) {
                val (subject, body) = mail
                val recipient = feedbackRecipient()
                cmd("MAIL FROM:<" + email + ">")
                expect("250")
                cmd("RCPT TO:<" + recipient + ">")
                val rcpt = read()
                if (!rcpt.startsWith("250") && !rcpt.startsWith("251")) throw IOException(rcpt)
                cmd("DATA")
                expect("354")
                val subject64 = Base64.getEncoder().encodeToString(subject.toByteArray(Charsets.UTF_8))
                val body64 = Base64.getMimeEncoder(76, "\r\n".toByteArray())
                    .encodeToString(body.toByteArray(Charsets.UTF_8))
                output.write(
                    "From: <" + email + ">\r\n" +
                        "To: <" + recipient + ">\r\n" +
                        "Subject: =?UTF-8?B?" + subject64 + "?=\r\n" +
                        "MIME-Version: 1.0\r\n" +
                        "Content-Type: text/plain; charset=UTF-8\r\n" +
                        "Content-Transfer-Encoding: base64\r\n\r\n" +
                        body64 + "\r\n.\r\n"
                )
                output.flush()
                expect("250")
            }
            cmd("QUIT")
            runCatching { read() }
        } finally {
            runCatching { socket.close() }
        }
    }

    suspend fun verifyGithub(token: String) = withContext(Dispatchers.IO) {
        val req = Request.Builder()
            .url("https://api.github.com/repos/siye4366/xiaocheng-Tool/issues?per_page=1")
            .header("Authorization", "Bearer " + token.trim())
            .header("Accept", "application/vnd.github+json")
            .header("User-Agent", "XiaoCheng-Android")
            .build()
        http.newCall(req).execute().use { resp ->
            val body = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                val msg = runCatching { JSONObject(body).optString("message") }.getOrNull().orEmpty()
                throw IOException("GitHub Token 无法访问该仓库 Issues（" + resp.code + "）" + if (msg.isBlank()) "" else "：" + msg)
            }
        }
    }

    suspend fun sendGithub(token: String, title: String, body: String) = withContext(Dispatchers.IO) {
        val payload = JSONObject().apply {
            put("title", title.take(120))
            put("body", body)
        }
        val req = Request.Builder()
            .url("https://api.github.com/repos/siye4366/xiaocheng-Tool/issues")
            .header("Authorization", "Bearer " + token.trim())
            .header("Accept", "application/vnd.github+json")
            .header("User-Agent", "XiaoCheng-Android")
            .post(payload.toString().toRequestBody(jsonMedia))
            .build()
        http.newCall(req).execute().use { resp ->
            val text = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                val msg = runCatching { JSONObject(text).optString("message") }.getOrNull().orEmpty()
                throw IOException("反馈提交失败（" + resp.code + "）" + if (msg.isBlank()) "" else "：" + msg)
            }
        }
    }
}
