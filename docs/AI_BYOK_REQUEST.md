# AI 서버 변경 요청: 사용자의 GMS 키로 호출하기

받는 사람: 주미님 / 보내는 사람: 기림 / 2026-12-23

사용자가 마이페이지에 본인 GMS 키를 넣으면, 크레딧을 쓰지 않는 대신 그 키로 Claude를 부르려고 해요.
Spring은 준비됐고, AI 서버가 `X-GMS-Key` 헤더를 읽어야 켤 수 있어요. **그 전에는 헤더가 무시되고 서버 키로 호출돼서, 기능을 꺼 두었어요.**

## 약속
| 항목 | 내용 |
| --- | --- |
| 헤더 | `X-GMS-Key: <사용자의 GMS 키>`. 사용자가 키를 넣었을 때만 보냄 |
| 보내는 경로 | `/mood/now`, `/mood/pursuit`, `/report`, `/rag/ask`, `/report/questions` |
| 헤더가 없거나 비어 있으면 | 지금처럼 `.env`의 `GMS_KEY` |
| 헤더의 키로 실패하면 | **서버 키로 다시 부르지 않기.** 지금처럼 준비된 문장(`source: fallback`) |
| 응답 형식 | 그대로 |

## 바꿀 곳
`gms.py`: `ask()`를 부르는 함수들의 인자를 바꾸지 않아도 되게 `ContextVar`를 써요.
```python
import contextvars

# 이번 요청에서 쓸 사용자의 GMS 키 (X-GMS-Key 헤더). 비어 있으면 .env의 GMS_KEY를 쓴다
user_key = contextvars.ContextVar("user_gms_key", default="")

# ask() 안
key = user_key.get() or _setting("GMS_KEY")
```

`engine_server.py`: `async def`여야 해요.
```python
import gms

async def use_user_key(x_gms_key: str = Header(default="")):
    gms.user_key.set(x_gms_key.strip())

# 위 5개 경로에만
@app.post("/report", dependencies=[Depends(check_key), Depends(use_user_key)])
```

## 주의할 점
- **`use_user_key`를 일반 `def`로 만들면 안 돼요.** FastAPI가 다른 스레드에서 실행해서 값이 사라지고, 오류 없이 서버 키로 호출돼요 (작은 예제로 확인함)
- `ThreadPoolExecutor` 안에서 `ask()`를 부르면 값이 넘어가지 않아요. 지금은 `mood_report()`만 해당하고 서버에서는 안 쓰지만, 쓰게 되면 `pool.submit(contextvars.copy_context().run, now_mood, original)`처럼 넘겨야 해요
- 키가 로그, 응답, 파일에 남지 않게 해주세요. `ask()`의 오류 문구는 `replace(key, "***")`가 사용자 키에도 그대로 적용돼요. 요청 헤더를 통째로 로그에 찍지만 않으면 돼요
- `RAG_GMS_ENABLED`, `GMS_ENABLED` 설정은 사용자 키가 있어도 그대로 적용해 주세요

## 확인할 것
- [ ] 헤더를 보내면 GMS 요청의 `x-api-key`가 그 키인지 (5개 경로 모두)
- [ ] 바로 다음에 헤더 없이 보내면 서버 키로 돌아오는지
- [ ] 틀린 키를 보내면 준비된 문장이 오고, 서버 키로는 호출하지 않는지
- [ ] 로그에 키가 없는지

## 있으면 좋은 것 (나중에 해도 돼요)
`/report`와 `/rag/ask` 응답에도 `/mood/*`처럼 `source: "llm" | "fallback"`이 있으면, 준비된 문장으로 답했을 때 크레딧을 돌려줄 수 있어요.

반영되면 알려주세요. Spring 쪽에서 `OWN_GMS_KEY_ENABLED=true`로 켤게요.
