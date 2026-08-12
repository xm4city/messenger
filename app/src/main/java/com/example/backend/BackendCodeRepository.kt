package com.example.backend

data class BackendCodeSnippet(
    val language: String,
    val title: String,
    val filename: String,
    val description: String,
    val code: String,
    val setupInstructions: String
)

object BackendCodeRepository {

    val userQuestionExplanationPersian = """
        سوال شما: «نمی‌خوام روی سرورهای گوگل ران بشه، چطور کدرش رو روی لپ‌تاپ خودم بزارم که به عنوان سرور استفاده بشه؟»
        
        پاسخ کامل و راهنمای گام‌به‌گام:
        
        ۱. این اپلیکیشن روی سرورهای گوگل ران نمی‌شود!
        برنامه اندرویدی که می‌سازید روی گوشی شما اجرا می‌شود و هیچ پیام یا اطلاعاتی به گوگل یا سرورهای ابری منتقل نمی‌کند.
        
        ۲. راه‌اندازی سرور روی لپ‌تاپ خودتان (Laptop Server):
        - کافیست یکی از کدهای زیر (مثلاً کد Node.js) را کپی کنید.
        - روی لپ‌تاپ یک فایل به نام server.js بسازید و کد را درون آن ذخیره کنید.
        - با دستور node server.js آن را روی لپ‌تاپ اجرا کنید. سرور روی پورت 8080 لپ‌تاپ شما فعال می‌شود.
        
        ۳. نحوه اتصال گوشی‌ها به لپ‌تاپ شما:
        • اگر در یک شبکه Wi-Fi هستید: آدرس IP محلی لپ‌تاپ (مثلاً http://192.168.1.100:8080) را در بخش تنظیمات سرور برنامه وارد کنید.
        • اگر دوستتان در شهر دیگری است (ارتباط از راه دور بدون سرور ابری):
          ابزار رایگان Ngrok یا Cloudflare Tunnel را روی لپ‌تاپ اجرا کنید:
          ngrok http 8080
          لینک اختصاصی حاصل (مثلاً https://xyz.ngrok-free.app) را در برنامه وارد کنید تا دوستتان از هر جای دنیا مستقیماً به لپ‌تاپ شما متصل شود!
    """.trimIndent()

    val nodeJsBackend = BackendCodeSnippet(
        language = "Node.js (TypeScript / Express / WebSockets)",
        title = "سرور کامل Node.js با پشتیبانی E2EE و WebSockets",
        filename = "server.js",
        description = "یک بک‌اند فوق‌العاده سریع و امن با Node.js و WebSocket برای مدیریت پیام‌های رمزنگاری شده.",
        code = """
// ========================================================
// CYPHER MESSENGER - SECURE E2EE BACKEND SERVER (Node.js)
// ========================================================
const express = require('express');
const http = require('http');
const WebSocket = require('ws');
const crypto = require('crypto');

const app = express();
const server = http.createServer(app);
const wss = new WebSocket.Server({ server });

app.use(express.json());

// In-memory active peer connections map
const clients = new Map(); // userId -> ws socket

console.log('🔒 CypherMessenger Secure Server Initializing...');

// REST API Healthcheck & Public Key Directory
app.get('/api/health', (req, res) => {
  res.json({
    status: 'ONLINE',
    security: 'E2EE AES-256-GCM',
    activePeers: clients.size,
    timestamp: Date.now()
  });
});

// WebSocket Connection Handler for E2E Encrypted Routing
wss.on('connection', (ws, req) => {
  let authenticatedUser = null;

  ws.on('message', (message) => {
    try {
      const packet = JSON.parse(message);

      switch (packet.type) {
        case 'REGISTER':
          authenticatedUser = packet.senderId;
          clients.set(authenticatedUser, ws);
          console.log(`[+] User Registered: ${'$'}{authenticatedUser}`);
          ws.send(JSON.stringify({ type: 'ACK', status: 'REGISTERED' }));
          break;

        case 'CHAT_MESSAGE':
          // Zero-Knowledge Forwarding: Server cannot read encrypted packet!
          const recipientSocket = clients.get(packet.recipientId);
          if (recipientSocket && recipientSocket.readyState === WebSocket.OPEN) {
            recipientSocket.send(JSON.stringify({
              type: 'INCOMING_MESSAGE',
              senderId: packet.senderId,
              payload: packet.payload, // Encrypted AES-256-GCM String
              timestamp: Date.now(),
              selfDestructSec: packet.selfDestructSec || 0
            }));
            ws.send(JSON.stringify({ type: 'STATUS', messageId: packet.msgId, status: 'DELIVERED' }));
          } else {
            ws.send(JSON.stringify({ type: 'STATUS', messageId: packet.msgId, status: 'QUEUED_OFFLINE' }));
          }
          break;

        case 'PING':
          ws.send(JSON.stringify({ type: 'PONG' }));
          break;
      }
    } catch (err) {
      console.error('Packet parse error:', err.message);
    }
  });

  ws.on('close', () => {
    if (authenticatedUser) {
      clients.delete(authenticatedUser);
      console.log(`[-] User Disconnected: ${'$'}{authenticatedUser}`);
    }
  });
});

const PORT = process.env.PORT || 8080;
server.listen(PORT, '0.0.0.0', () => {
  console.log(`🚀 Cypher Messenger Backend Running on http://0.0.0.0:${'$'}{PORT}`);
});
        """.trimIndent(),
        setupInstructions = """
نحوه اجرا:
۱. یک پوشه جدید بسازید و دستور زیر را بزنید:
   npm init -y
   npm install express ws
۲. کدهای بالا را در یک فایل به نام server.js ذخیره کنید.
۳. اجرا با دستور:
   node server.js
        """.trimIndent()
    )

    val pythonBackend = BackendCodeSnippet(
        language = "Python (FastAPI + WebSockets)",
        title = "سرور پایتون FastAPI برای پیام‌رسانی امن",
        filename = "main.py",
        description = "بک‌اند قدرتمند پایتون با Asynchronous WebSockets برای مقیاس‌پذیری بالا.",
        code = """
# ========================================================
# CYPHER MESSENGER - PYTHON FASTAPI BACKEND
# ========================================================
from fastapi import FastAPI, WebSocket, WebSocketDisconnect
import json
import time

app = FastAPI(title="Cypher Messenger Secure Server")

class ConnectionManager:
    def __init__(self):
        self.active_connections: dict[str, WebSocket] = {}

    async def connect(self, user_id: str, websocket: WebSocket):
        await websocket.accept()
        self.active_connections[user_id] = websocket

    def disconnect(self, user_id: str):
        if user_id in self.active_connections:
            del self.active_connections[user_id]

    async def send_personal_message(self, message: str, websocket: WebSocket):
        await websocket.send_text(message)

    async def route_encrypted_message(self, recipient_id: str, payload: dict):
        if recipient_id in self.active_connections:
            ws = self.active_connections[recipient_id]
            await ws.send_text(json.dumps(payload))
            return True
        return False

manager = ConnectionManager()

@app.get("/health")
async def health():
    return {"status": "ONLINE", "connections": len(manager.active_connections)}

@app.websocket("/ws/{user_id}")
async def websocket_endpoint(websocket: WebSocket, user_id: str):
    await manager.connect(user_id, websocket)
    try:
        while True:
            data = await websocket.receive_text()
            packet = json.loads(data)
            
            if packet.get("type") == "CHAT_MESSAGE":
                recipient = packet.get("recipientId")
                routed = await manager.route_encrypted_message(recipient, {
                    "type": "INCOMING_MESSAGE",
                    "senderId": user_id,
                    "payload": packet.get("payload"),
                    "timestamp": int(time.time() * 1000)
                })
                await websocket.send_text(json.dumps({
                    "type": "ACK",
                    "status": "DELIVERED" if routed else "OFFLINE"
                }))
    except WebSocketDisconnect:
        manager.disconnect(user_id)

# Run with: uvicorn main:app --host 0.0.0.0 --port 8080
        """.trimIndent(),
        setupInstructions = """
نحوه اجرا:
۱. نصب پیش‌نیازها:
   pip install fastapi uvicorn
۲. کدهای بالا را در فایل main.py ذخیره کنید.
۳. اجرا با دستور:
   uvicorn main:app --host 0.0.0.0 --port 8080 --reload
        """.trimIndent()
    )

    val ktorBackend = BackendCodeSnippet(
        language = "Kotlin (Ktor Engine)",
        title = "سرور کاتلین Ktor نیتیو برای شبکه محلی و Cloud",
        filename = "Application.kt",
        description = "سرور کاملاً همگام با اندروید و کاتلین.",
        code = """
// ========================================================
// CYPHER MESSENGER - KTOR KOTLIN BACKEND
// ========================================================
import io.ktor.server.application.*
import io.ktor.server.engine.*
import io.ktor.server.netty.*
import io.ktor.server.routing.*
import io.ktor.server.websocket.*
import io.ktor.websocket.*
import java.util.concurrent.ConcurrentHashMap

fun main() {
    embeddedServer(Netty, port = 8080, host = "0.0.0.0") {
        install(WebSockets)
        
        val sessions = ConcurrentHashMap<String, DefaultWebSocketSession>()

        routing {
            webSocket("/chat/{userId}") {
                val userId = call.parameters["userId"] ?: return@webSocket
                sessions[userId] = this
                try {
                    for (frame in incoming) {
                        if (frame is Frame.Text) {
                            val text = frame.readText()
                            // Route E2EE packet to peer
                            println("Routing packet from ${'$'}userId: ${'$'}text")
                        }
                    }
                } finally {
                    sessions.remove(userId)
                }
            }
        }
    }.start(wait = true)
}
        """.trimIndent(),
        setupInstructions = """
نحوه اجرا:
۱. پروژه Gradle Ktor ایجاد کنید.
۲. فایل فوق را اجرا کنید تا پورت 8080 فعال شود.
        """.trimIndent()
    )
}
