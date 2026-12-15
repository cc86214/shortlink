#!/usr/bin/env python3
"""短链服务签名调用示例。

演示 API Key + HMAC-SHA256 签名的计算方式，运行前请先启动服务并导入 sql/schema.sql。
"""
import hashlib
import hmac
import json
import time
import urllib.request
import uuid

BASE_URL = "http://localhost:8080"
API_KEY = "ak_demo"
API_SECRET = "secret_demo"


def sign(method: str, path: str, timestamp: str, nonce: str, body: bytes) -> str:
    canonical = "\n".join([
        method,
        path,
        timestamp,
        nonce,
        hashlib.sha256(body).hexdigest(),
    ])
    return hmac.new(API_SECRET.encode("utf-8"), canonical.encode("utf-8"), hashlib.sha256).hexdigest()


def main() -> None:
    path = "/api/v1/links"
    body = json.dumps({
        "longUrl": "https://example.com/hello",
        "requestId": str(uuid.uuid4()),
    }, separators=(",", ":")).encode("utf-8")

    timestamp = str(int(time.time()))
    nonce = uuid.uuid4().hex
    headers = {
        "Content-Type": "application/json",
        "X-Api-Key": API_KEY,
        "X-Timestamp": timestamp,
        "X-Nonce": nonce,
        "X-Sign": sign("POST", path, timestamp, nonce, body),
    }

    request = urllib.request.Request(BASE_URL + path, data=body, headers=headers, method="POST")
    with urllib.request.urlopen(request) as response:
        print(response.status)
        print(response.read().decode("utf-8"))


if __name__ == "__main__":
    main()
