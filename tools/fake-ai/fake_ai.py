"""부하테스트용 가짜 AI 서버 (yeoksamunni-AI engine_server.py 흉내)

- 진짜 AI(GMS)를 부르지 않아서 토큰이 들지 않음
- 모든 응답 전에 DELAY초 기다림 (AI가 생각하는 시간 흉내)
- 경로별 호출 수를 셈: GET /count, 초기화: POST /count/reset
- 특정 경로만 실패시키기: FAIL="/mood/now:500" 또는 FAIL="/mood/now:slow" (65초 지연 → Spring 읽기 시간 60초 초과)

실행: python3 tools/fake-ai/fake_ai.py            (기본 8001번, 5초 지연)
      DELAY=5 FAIL=/mood/now:500 python3 tools/fake-ai/fake_ai.py
Spring: ENGINE_URL=http://localhost:8001 ./mvnw spring-boot:run
"""
import json
import os
import threading
import time
from collections import Counter
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer

PORT = int(os.environ.get("PORT", "8001"))
DELAY = float(os.environ.get("DELAY", "5"))
FAIL = dict(x.split(":", 1) for x in os.environ.get("FAIL", "").split(",") if ":" in x)

counts = Counter()
lock = threading.Lock()

RESPONSES = {
    "/face-shape": {"frontal": True, "retake": None,
                    "face_shape": {"shape": "oval", "desc": "계란형", "mixed_with": None}, "features": {}},
    "/mood/now": {"line": "차분하고 단정한 분위기예요", "types": ["청순"], "source": "llm"},
    "/mood/pursuit": {"line": "맑고 깨끗한 청순한 분위기", "types": ["청순"], "source": "llm"},
    "/report": {
        "recommendations": [{
            "procedure": "울쎄라", "score": 5.0, "level": "추천",
            "cost": {"text": "80~130만원", "basis": "300샷 1회"},
            "because": [{"filter": "F1_jaw_lift"}],
            "alternatives": [{"procedure": "슈링크", "score": 2.5}],
        }],
        "reasons": {"울쎄라": "턱선을 올리는 편집을 했어요"},
        "summary": "턱선과 피부결을 중심으로 정리했어요",
    },
    "/report/questions": {"questions": []},
    "/rag/ask": {"answer": "가짜 서버의 답변이에요", "sources": [], "urgent": False},
}


class Handler(BaseHTTPRequestHandler):
    protocol_version = "HTTP/1.1"

    def log_message(self, *args):  # 요청마다 찍히는 로그는 끔
        pass

    def send_json(self, status, body):
        data = json.dumps(body, ensure_ascii=False).encode()
        self.send_response(status)
        self.send_header("Content-Type", "application/json")
        self.send_header("Content-Length", str(len(data)))
        self.end_headers()
        self.wfile.write(data)

    # 본문을 끝까지 읽어서 버림. 남아 있으면 같은 연결로 온 다음 요청이 깨져서 Spring에 503이 섞임
    # Spring은 길이를 적지 않고 나눠서(chunked) 보냄
    def skip_body(self):
        if self.headers.get("Transfer-Encoding", "").lower() != "chunked":
            self.rfile.read(int(self.headers.get("Content-Length") or 0))
            return
        while size := int(self.rfile.readline().split(b";")[0], 16):
            self.rfile.read(size + 2)  # 조각 뒤의 줄바꿈까지
        while self.rfile.readline().strip():
            pass

    def do_GET(self):
        if self.path == "/count":
            with lock:
                return self.send_json(200, {"total": sum(counts.values()), "paths": dict(counts)})
        if self.path == "/health":
            return self.send_json(200, {"ok": True})
        self.send_json(404, {"detail": "없는 경로"})

    def do_POST(self):
        self.skip_body()
        if self.path == "/count/reset":
            with lock:
                counts.clear()
            return self.send_json(200, {"ok": True})
        if self.path not in RESPONSES:
            return self.send_json(404, {"detail": "가짜 서버에 없는 경로"})
        with lock:
            counts[self.path] += 1
        mode = FAIL.get(self.path)
        time.sleep(65 if mode == "slow" else DELAY)
        if mode == "500":
            return self.send_json(500, {"detail": "가짜 서버가 일부러 낸 오류"})
        self.send_json(200, RESPONSES[self.path])


if __name__ == "__main__":
    print(f"가짜 AI 서버: http://localhost:{PORT}  지연 {DELAY}초  실패 {FAIL or '없음'}")
    ThreadingHTTPServer(("0.0.0.0", PORT), Handler).serve_forever()
