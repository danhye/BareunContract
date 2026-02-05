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
import redis

app = FastAPI()
load_dotenv()

RABBIT_HOST = os.getenv("RABBITMQ_HOST", "localhost")
RABBIT_PORT = int(os.getenv("RABBITMQ_PORT", "5672"))
RABBIT_USER = os.getenv("RABBITMQ_USER", "guest")
RABBIT_PASS = os.getenv("RABBITMQ_PASS", "guest")
RABBIT_EXCHANGE = os.getenv("RABBITMQ_EXCHANGE", "ai.analysis.exchange")
RABBIT_QUEUE = os.getenv("RABBITMQ_QUEUE", "ai.analysis.queue")
RABBIT_ROUTING_KEY = os.getenv("RABBITMQ_ROUTING_KEY", "ai.analysis")
RABBIT_ENABLED = os.getenv("RABBITMQ_ENABLED", "true").lower() == "true"

REDIS_HOST = os.getenv("REDIS_HOST", "localhost")
REDIS_PORT = int(os.getenv("REDIS_PORT", "6379"))
REDIS_DB = int(os.getenv("REDIS_DB", "0"))
LOCK_TTL_SEC = int(os.getenv("ANALYSIS_LOCK_TTL_SEC", "3600"))
LATEST_SENT_AT_KEY = os.getenv("LATEST_SENT_AT_KEY", "analysis:latest:sentAt")
CANCEL_PREFIX = os.getenv("CANCEL_PREFIX", "analysis:cancel:")
redis_client = redis.Redis(host=REDIS_HOST, port=REDIS_PORT, db=REDIS_DB, decode_responses=True)

@app.on_event("startup")
def start_mq_consumer() -> None:
    if not RABBIT_ENABLED:
        print("ℹ️ [MQ] Disabled via RABBITMQ_ENABLED=false")
        return
    t = threading.Thread(target=start_consumer, daemon=True)
    t.start()


def publish_callback(contract_id: str, results: list) -> None:
    payload = {
        "contractId": contract_id,
        "payload": results
    }
    httpx.post(
        "http://localhost:8080/api/contracts/callback",
        json=payload,
        timeout=400.0
    )


class ContractRequest(BaseModel):
    input_chunks: List[Dict[str, Any]]


async def analyze_text(text: str, contract_id: str) -> None:
    api_key = os.getenv("GMS_KEY")
    if not api_key:
        raise ValueError("GMS_KEY not set")

    start_ms = time.time_ns() // 1_000_000
    clean_data_list = await process_contract_and_tag(text, api_key)
    result = await analyze_contract_with_rag(clean_data_list, api_key)
    publish_callback(contract_id, result)
    end_ms = time.time_ns() // 1_000_000
    print(f"[AI] analysis_ms={end_ms - start_ms} contractId={contract_id}")


def acquire_lock(contract_id: str) -> bool:
    key = f"analysis:lock:{contract_id}"
    return bool(redis_client.set(key, "1", nx=True, ex=LOCK_TTL_SEC))


def release_lock(contract_id: str) -> None:
    key = f"analysis:lock:{contract_id}"
    try:
        redis_client.delete(key)
    except Exception:
        pass


def run_analysis_with_lock(text: str, contract_id: str) -> None:
    try:
        run_async(analyze_text(text, contract_id))
    finally:
        release_lock(contract_id)

def is_stale(sent_at: int | None) -> bool:
    if sent_at is None:
        return False
    try:
        latest = redis_client.get(LATEST_SENT_AT_KEY)
        if not latest:
            return False
        return int(sent_at) < int(latest)
    except Exception:
        return False

def is_cancelled(contract_id: str) -> bool:
    try:
        return redis_client.get(CANCEL_PREFIX + contract_id) is not None
    except Exception:
        return False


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
    contractId: str = Form(...)
):
    try:
        content = await file.read()
        request = content.decode("utf-8")

        await analyze_text(request, contractId)
        return {"status": "success"}

    except Exception as e:
        raise HTTPException(status_code=500, detail=str(e))


def start_consumer() -> None:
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
    channel.queue_bind(queue=RABBIT_QUEUE, exchange=RABBIT_EXCHANGE, routing_key=RABBIT_ROUTING_KEY)

    def on_message(ch, method, properties, body) -> None:
        try:
            payload = json.loads(body)
            contract_id = payload.get("contractId")
            payload_path = payload.get("payloadPath")
            sent_at = payload.get("sentAt")
            if sent_at:
                now_ms = time.time_ns() // 1_000_000
                print(f"[MQ] queue_wait_ms={now_ms - int(sent_at)} contractId={contract_id}")
            if not payload_path:
                raise ValueError("payloadPath missing")

            with open(payload_path, "r", encoding="utf-8") as f:
                text = f.read()

            ch.basic_ack(delivery_tag=method.delivery_tag)
            if is_cancelled(contract_id):
                print(f"[MQ] cancelled skipped contractId={contract_id}")
                return
            if is_stale(sent_at):
                print(f"[MQ] stale skipped (latest exists) contractId={contract_id}")
                return
            if not acquire_lock(contract_id):
                print(f"[MQ] duplicate skipped (lock exists) contractId={contract_id}")
                return
            threading.Thread(
                target=lambda: run_analysis_with_lock(text, contract_id),
                daemon=True
            ).start()
        except Exception as e:
            print(f"[MQ] message 처리 실패: {e}")
            try:
                print(f"    payload={payload}")
            except Exception:
                pass
            ch.basic_nack(delivery_tag=method.delivery_tag, requeue=False)

    try:
        channel.basic_consume(queue=RABBIT_QUEUE, on_message_callback=on_message, auto_ack=False)
        channel.start_consuming()
    except Exception as e:
        print(f"[MQ] consumer stopped: {e}")


if __name__ == "__main__":
    start_consumer()



