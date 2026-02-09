# ai/main.py

from fastapi import FastAPI, HTTPException, BackgroundTasks, UploadFile, File, Form
from pydantic import BaseModel
from typing import List, Dict, Any
import os
from dotenv import load_dotenv
from rag_output import analyze_contract_with_rag
from category_tagging import process_contract_and_tag
import httpx
import pika
import json
import threading
import asyncio
import time
import traceback

app = FastAPI()
load_dotenv()

import threading

RABBIT_HOST = os.getenv("RABBITMQ_HOST", "localhost")
RABBIT_PORT = int(os.getenv("RABBITMQ_PORT", "5672"))
RABBIT_USER = os.getenv("RABBITMQ_USER", "guest")
RABBIT_PASS = os.getenv("RABBITMQ_PASS", "guest")
RABBIT_EXCHANGE = os.getenv("RABBITMQ_EXCHANGE", "ai.analysis.exchange")
RABBIT_QUEUE = os.getenv("RABBITMQ_QUEUE", "ai.analysis.queue")
RABBIT_ROUTING_KEY = os.getenv("RABBITMQ_ROUTING_KEY", "ai.analysis")
RABBIT_ENABLED = os.getenv("RABBITMQ_ENABLED", "true").lower() == "true"
BACKEND_BASE_URL = os.getenv("BACKEND_BASE_URL", "http://backend:8080")

@app.on_event("startup")
def start_mq_consumer() -> None:
    print("[Sys] FastAPI StartUp", flush=True)
    if not RABBIT_ENABLED:
        print("ℹ️ [MQ] Disabled via RABBITMQ_ENABLED=false")
        return
    t = threading.Thread(target=start_consumer, daemon=True)
    t.start()
    print("[Sys] MQ Consumer 스레드 발사 완료", flush=True)


def publish_callback(contract_id: str, results: list) -> None:
    payload = {
        "contractId": contract_id,
        "payload": results
    }
    httpx.post(
        f"{BACKEND_BASE_URL}/api/contracts/callback",
        json=payload,
        timeout=400.0
    )

def publish_progress(contract_id: str, ai_token: str, step: str, status: str, error: dict | None = None) -> None:
    payload = {
        "step": step,
        "status": status,
        "error": error
    }
    # ai_token이 없어도 요청은 보냄 (Backend가 required=false로 처리함)
    headers = {
        "X-AI-TOKEN": ai_token if ai_token else "", 
        "Idempotency-Key": f"{contract_id}:{step}:{status}"
    }
    if step == "CATEGORY_SCAN":
        url = f"{BACKEND_BASE_URL}/api/contracts/{contract_id}/category-scan"
    else:
        url = f"{BACKEND_BASE_URL}/api/contracts/{contract_id}/toxic-analysis"
    httpx.post(url, json=payload, headers=headers, timeout=30.0)

class ContractRequest(BaseModel):
    input_chunks: List[Dict[str, Any]]


async def analyze_text(text: str, contract_id: str, ai_token: str | None) -> None:
    api_key = os.getenv("GMS_KEY")
    if not api_key:
        raise ValueError("GMS_KEY not set")

    start_ms = time.time_ns() // 1_000_000
    current_step = None
    try:
        current_step = "CATEGORY_SCAN"
        publish_progress(contract_id, ai_token, "CATEGORY_SCAN", "IN_PROGRESS")
        clean_data_list = await process_contract_and_tag(text, api_key)
        publish_progress(contract_id, ai_token, "CATEGORY_SCAN", "DONE")

        current_step = "TOXIC_ANALYSIS"
        publish_progress(contract_id, ai_token, "TOXIC_ANALYSIS", "IN_PROGRESS")
        result = await analyze_contract_with_rag(clean_data_list, api_key)
        publish_progress(contract_id, ai_token, "TOXIC_ANALYSIS", "DONE")

        publish_callback(contract_id, result)
    except Exception as e:
        if current_step:
            publish_progress(
                contract_id,
                ai_token,
                current_step,
                "FAILED",
                {"code": "AI_FAILED", "message": str(e)}
            )
        raise
    end_ms = time.time_ns() // 1_000_000
    print(f"[AI] analysis_ms={end_ms - start_ms} contractId={contract_id}")


def run_async(coro) -> None:
    loop = asyncio.new_event_loop()
    try:
        asyncio.set_event_loop(loop)
        loop.run_until_complete(coro)
        loop.run_until_complete(loop.shutdown_asyncgens())
    finally:
        asyncio.set_event_loop(None)
        loop.close()


@app.post("/analyze-file")
async def analyze_contract(
    background_tasks: BackgroundTasks,
    file: UploadFile = File(...),
    contractId: str = Form(...),
    aiToken: str = Form(None)
):
    try:
        content = await file.read()
        request = content.decode("utf-8")

        await analyze_text(request, contractId, aiToken)
        return {"status": "success"}

    except Exception as e:
        raise HTTPException(status_code=500, detail=str(e))


def start_consumer() -> None:
    host = "rabbitmq"
    port = 5672
    user = "guest"
    pw = "guest"
    queue_name = "ai.analysis.queue"
    print(f"[MQ] {host}:{port} 연결 시도 중...", flush=True)
    credentials = pika.PlainCredentials(RABBIT_USER, RABBIT_PASS)
    params = pika.ConnectionParameters(
        host=RABBIT_HOST,
        port=RABBIT_PORT,
        credentials=credentials,
        heartbeat=300
    )
    try:
        connection = pika.BlockingConnection(params)
    except Exception as e:
        print(f"[MQ] Connection failed: {e}")
        return
    channel = connection.channel()

    channel.exchange_declare(exchange=RABBIT_EXCHANGE, exchange_type="direct", durable=True)
    mq_arguments = {'x-dead-letter-exchange': 'ai.analysis.dlx', 'x-dead-letter-routing-key': 'ai.analysis.dlq'}
    channel.queue_declare(queue=RABBIT_QUEUE, durable=True, arguments=mq_arguments)
    channel.queue_bind(queue=RABBIT_QUEUE, exchange=RABBIT_EXCHANGE, routing_key=RABBIT_ROUTING_KEY)



    def on_message(ch, method, properties, body) -> None:
        print(f"\n[MQ] 수신됨: {body.decode()}", flush=True)
        try:
            payload = json.loads(body)
            contract_id = payload.get("contractId")
            payload_path = payload.get("payloadPath")
            ai_token = payload.get("aiToken")
            sent_at = payload.get("sentAt")
            print(f"[MQ] 파일 읽기 시도: {payload_path}")
            if sent_at:
                now_ms = time.time_ns() // 1_000_000
                print(f"[MQ] queue_wait_ms={now_ms - int(sent_at)} contractId={contract_id}")
            if not payload_path:
                raise ValueError("payloadPath missing")

            with open(payload_path, "r", encoding="utf-8") as f:
                text = f.read()

            # Run async analysis in this consumer thread with its own loop
            threading.Thread(
                target=lambda: run_async(analyze_text(text, contract_id, ai_token)),
                daemon=True
            ).start()
            ch.basic_ack(delivery_tag=method.delivery_tag)
        except Exception as e:
            print(f"[MQ] message 처리 실패: {e}")
            traceback.print_exc()
            try:
                print(f"    payload={payload}")
            except Exception:
                pass
            ch.basic_nack(delivery_tag=method.delivery_tag, requeue=False)

    try:
        channel.basic_consume(queue=RABBIT_QUEUE, on_message_callback=on_message, auto_ack=False)
        print(f"[MQ] Consummer '{RABBIT_QUEUE}' 큐에서 대기중")
        channel.start_consuming()
    except Exception as e:
        print(f"[MQ] consumer stopped: {e}")


threading.Thread(target=start_consumer, daemon=True).start()
if __name__ == "__main__":
    start_consumer()



