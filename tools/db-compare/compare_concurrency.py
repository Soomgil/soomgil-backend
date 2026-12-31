"""같은 요청을 동시에 보내 두 버전의 응답 상태와 최종 데이터를 비교한다.

사용: python compare_concurrency.py <PostgreSQL 앱 주소> <MySQL 앱 주소> <비밀번호>
데모 데이터를 바꾸므로 일회용 DB에서만 쓴다.
"""
import collections, os, threading
exec(open(os.path.join(os.path.dirname(os.path.abspath(__file__)), "compare_writes.py"), encoding="utf8").read().split("def run(base):")[0])
ROUNDS, USERS = 12, ("demo1", "demo2", "seoyeon", "hana")

def run(base):
    tok, ws, me, out = {}, {}, {}, collections.OrderedDict()
    def do(who, method, path, body=None):
        req = urllib.request.Request(base + "/api/v1" + path, None if body is None else json.dumps(body).encode(), method=method)
        for k, v in (("Content-Type", "application/json"), ("Authorization", "Bearer " + tok[who]), ("X-Soomgil-WebSocket-Session-Id", ws[who][1])): req.add_header(k, v)
        try:
            with urllib.request.urlopen(req, timeout=60) as r: status, raw = r.status, r.read()
        except urllib.error.HTTPError as e: status, raw = e.code, e.read()
        return status, (json.loads(raw) if raw else {})
    def together(name, calls):
        gate = threading.Barrier(len(calls))
        def one(c): gate.wait(); return do(*c)
        with cf.ThreadPoolExecutor(len(calls)) as pool: got = list(pool.map(one, calls))
        out.setdefault(name, collections.Counter()).update(s for s, _ in got); return got
    def check(name, ok): out.setdefault("데이터: " + name, collections.Counter())["맞음" if ok else "틀림"] += 1
    for u in USERS:
        tok[u] = call(base, "/auth/login", body={"email": u + "@soomgil.app", "password": PASSWORD})[1]["accessToken"]; ws[u] = open_socket(base, tok[u])
        m = call(base, "/me", tok[u])[1]; me[u] = m.get("id") or m.get("userId") or m["user"]["id"]
    def new_trip(title):
        t = do("demo1", "POST", "/trips", {"title": title, "legalRegionCodes": ["2600000000"], "startDate": "2027-01-10", "endDate": "2027-01-12"})[1]; T = "/trips/" + (t.get("id") or t["trip"]["id"])
        for u in USERS[1:]:
            i = do("demo1", "POST", T + "/invites", {"inviteeUserId": me[u]})[1]; code = i.get("inviteCode") or str(i.get("inviteUrl", "")).split("/")[-1]
            got = together("같은 초대를 6번 동시에 수락", [(u, "POST", f"/trip-invites/{code}/accept")] * 6); check("초대는 한 번만 수락", sum(s < 300 for s, _ in got) == 1)
        return T
    T = new_trip("동시 요청 1"); itin = lambda: do("demo1", "GET", T + "/itinerary")[1]; ver = lambda: itin().get("itineraryVersion", itin().get("version"))
    do("demo1", "POST", T + "/itinerary/days", {"baseVersion": ver(), "groupType": "DAY", "dayNumber": 1, "sortOrder": 1}); day = next(d["id"] for d in itin()["days"] if d.get("dayNumber") == 1)
    size = lambda: sum(len(d["items"]) for d in itin()["days"])
    for r in range(ROUNDS):
        v, before = ver(), size()
        got = together("같은 버전으로 장소를 8개 동시 추가", [(USERS[k % 4], "POST", T + "/itinerary/items", {"baseVersion": v, "itineraryDayId": day, "sortOrder": k, "itemType": "CUSTOM_PLACE", "placeName": f"{r}-{k}"}) for k in range(8)])
        won = sum(s < 300 for s, _ in got); check("한 명만 성공하고 버전도 1 증가", won == 1 and size() == before + 1 and ver() == v + 1)
        # 다른 여행 방에서 편집하는 사람들끼리 방해하지 않는지, 채팅까지 섞어서 본다
        together("일정 편집과 채팅을 섞어 동시에", [(USERS[k % 4], "POST", T + "/chat/messages", {"content": str(k)}) for k in range(6)] + [("demo1", "POST", T + "/itinerary/items", {"baseVersion": ver(), "itineraryDayId": day, "sortOrder": 0, "itemType": "CUSTOM_PLACE", "placeName": "섞음"})])
        d = next(d["id"] for d in itin()["days"] if d.get("dayNumber") == 1)
        got = together("같은 메모를 동시에 작성", [(u, "PUT", T + "/planning/notes", {"baseVersion": r, "scopeType": "TRIP", "content": f"{r} {u}"}) for u in USERS]); check("메모는 한 명만 저장", sum(s < 300 for s, _ in got) == 1)
    places = [str(x) for x in ("126508", "126435", "126436", "127282", "741109", "2660802", "1942299", "2871971")]
    for r in range(ROUNDS):
        together("한 명이 여러 장소를 동시에 스와이프", [("hana", "PUT", f"/places/KTO/{p}/swipe-reaction", {"reaction": ("LIKE", "SUPER_LIKE", "NOPE")[(k + r) % 3], "source": "HOME_BACKGROUND"}) for k, p in enumerate(places)])
        together("같은 장소를 동시에 스와이프", [("seoyeon", "PUT", "/places/KTO/126508/swipe-reaction", {"reaction": ("LIKE", "SUPER_LIKE", "NOPE")[(k + r) % 3], "source": "HOME_BACKGROUND"}) for k in range(8)])
        together("여러 명이 같은 장소를 스와이프", [(u, "PUT", "/places/KTO/126435/swipe-reaction", {"reaction": "SUPER_LIKE", "source": "HOME_BACKGROUND"}) for u in USERS])
        together("같은 장소를 동시에 저장", [("hana", "PUT", "/places/KTO/126435/save")] * 6); together("팔로우를 동시에", [("hana", "PUT", f"/users/{me['demo2']}/follow")] * 6)
        do("hana", "DELETE", f"/users/{me['demo2']}/follow")
        tags = [f"태그{r}가", f"태그{r}나", f"태그{r}다", f"태그{r}라"]
        got = together("같은 해시태그로 글을 동시에 발행", [(u, "POST", "/community/threads", {"content": f"동시 {r}"}) for u in USERS])
        H = "/community/threads/" + got[0][1]["id"]; together("좋아요를 4명이 3번씩 동시에", [(u, "PUT", H + "/like") for u in USERS for _ in range(3)])
        x = do("demo1", "GET", H)[1]; x = x.get("thread", x); check("좋아요 수는 4", x.get("likeCount") == 4)
        trip_version = ver(); posts = together("같은 새 해시태그로 여행기를 동시에 발행", [("demo1", "POST", "/community/posts", {"sourceTripId": T.split("/")[-1], "baseVersion": trip_version, "visibility": "PUBLIC", "title": f"글 {k}", "hashtags": tags[k % 4:] + tags[:k % 4]}) for k in range(4)])
    for r in range(4):
        V0 = new_trip(f"동시 투표 {r}"); do("demo1", "POST", V0 + "/vote-sessions", {"stickerAllowance": 3, "selectionCount": 2, "candidateCount": 5, "legalRegionCodes": ["2600000000"]}); c = do("demo1", "GET", V0 + "/vote-sessions/current")[1]; s = c.get("session") or c
        ids = sorted(k.get("id") or k.get("candidateId") for k in (c.get("candidates") or s.get("candidates"))); V = f"{V0}/vote-sessions/{s.get('id') or s.get('sessionId')}"
        together("스티커를 동시에 붙이기", [(u, "PUT", V + "/my-stickers", {"placements": [{"candidateId": ids[0], "stickerCount": 2}, {"candidateId": ids[1], "stickerCount": 1}]}) for u in USERS])
        together("4명이 동시에 투표 제출", [(u, "POST", V + "/my-submission") for u in USERS])
        n = sum(len(d["items"]) for d in do("demo1", "GET", V0 + "/itinerary")[1]["days"]); check("투표 결과가 일정에 한 번만 반영", n == 2)
    return out

results = [run(b) for b in BASES]
for name in results[0]:
    a, b = (dict(sorted(r[name].items(), key=str)) for r in results); print("같음" if a == b else "다름", "|", name, "|", a if a == b else f"PG {a}  /  MySQL {b}")
print("서버 오류(5xx)", [sum(n for c in r.values() for s, n in c.items() if isinstance(s, int) and s >= 500) for r in results])
