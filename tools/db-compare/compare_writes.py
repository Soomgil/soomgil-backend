"""PostgreSQL 버전과 MySQL 버전 앱에서 같은 쓰기 시나리오를 실행하고 단계별 응답을 비교한다.

사용: python compare_writes.py <PostgreSQL 앱 주소> <MySQL 앱 주소> <비밀번호>
앱이 새로 만든 식별자와 시각은 앱마다 다르므로 '처음 나온 순서'와 '시각'으로 바꿔 비교한다. 데모 데이터를 바꾸므로 일회용 DB에서만 쓴다.
"""
import base64, concurrent.futures as cf, re, socket, sys
sys.argv, args = [sys.argv[0], *sys.argv[1:3], "", ""], sys.argv[1:]
import importlib.util, os
source = open(os.path.join(os.path.dirname(os.path.abspath(__file__)), "compare_api.py"), encoding="utf8").read().split("def paths(")[0]
exec(source)
PASSWORD = args[2]
UUID, TIME = re.compile(r"[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}"), re.compile(r"20\d\d-\d\d-\d\dT[\d:.]+(?:Z|\+\d\d:\d\d)")

def open_socket(base, token):
    """협업 명령에 필요한 STOMP 세션을 열고 (소켓, 세션 식별자)를 돌려준다."""
    host, port = base.split("//")[1].split(":"); sock = socket.create_connection((host, int(port)), 20)
    sock.sendall(f"GET /ws HTTP/1.1\r\nHost: {host}:{port}\r\nUpgrade: websocket\r\nConnection: Upgrade\r\nSec-WebSocket-Key: {base64.b64encode(os.urandom(16)).decode()}\r\nSec-WebSocket-Version: 13\r\nOrigin: http://localhost:5173\r\n\r\n".encode())
    seen = b""
    while b"\r\n\r\n" not in seen: seen += sock.recv(4096)
    frame = f"CONNECT\naccept-version:1.2\nheart-beat:0,0\nAuthorization:Bearer {token}\n\n\0".encode(); mask = os.urandom(4)
    sock.sendall(b"\x81\xfe" + len(frame).to_bytes(2, "big") + mask + bytes(c ^ mask[i % 4] for i, c in enumerate(frame)))
    seen = seen.split(b"\r\n\r\n", 1)[1]
    while b"\0" not in seen[2:]: seen += sock.recv(4096)
    headers = dict(l.split(":", 1) for l in seen.decode("utf8", "ignore").split("\n\n")[0].splitlines() if ":" in l)
    return sock, next(v for k, v in headers.items() if "session" in k.lower())

def run(base):
    log, ids, tok, ws = [], {}, {}, {}
    def clean(v):
        if isinstance(v, dict): return {k: clean(x) for k, x in v.items() if k not in ("traceId", "accessToken", "refreshToken", "nextSeed", "commandEventId", "inviteCode", "inviteUrl", "shareToken")}
        if isinstance(v, list): return [clean(x) for x in v]
        if isinstance(v, str): return re.sub(r"(trip-invites/)\w+", r"\1*", TIME.sub("<시각>", UUID.sub(lambda m: f"#{ids.setdefault(m[0], len(ids))}", v)))
        return v
    def do(who, method, path, body=None, label=None):
        req = urllib.request.Request(base + "/api/v1" + path, None if body is None else json.dumps(body).encode(), method=method)
        req.add_header("Content-Type", "application/json")
        if who: req.add_header("Authorization", "Bearer " + tok[who]); req.add_header("X-Soomgil-WebSocket-Session-Id", ws[who][1])
        try:
            with urllib.request.urlopen(req, timeout=60) as r: status, raw = r.status, r.read()
        except urllib.error.HTTPError as e: status, raw = e.code, e.read()
        data = json.loads(raw) if raw else None
        if os.environ.get("SHOW"): print(base[-5:], method, path[-70:], status, str(data)[:170], flush=True)
        log.append((label or f"{method} {UUID.sub('*', path)}", status, clean(data)))
        return data or {}
    def rid(d, key):  # 명령 응답은 {"item": {...}}처럼 한 번 감싸여 온다
        return (d.get(key) or d).get("id")
    me = {}
    for u in ("demo1", "demo2", "seoyeon", "hana"):
        r = call(base, "/auth/login", body={"email": u + "@soomgil.app", "password": PASSWORD})[1]; tok[u] = r["accessToken"]; ws[u] = open_socket(base, tok[u])
        me[u] = call(base, "/me", tok[u])[1]; me[u] = me[u].get("id") or me[u].get("userId") or me[u]["user"]["id"]
    # 여행과 초대
    trip = do("demo1", "POST", "/trips", {"title": "MySQL 전환 확인 여행 🧳", "displayDestination": "부산", "legalRegionCodes": ["2600000000", "2635000000"], "startDate": "2027-01-10", "endDate": "2027-01-12"})
    tid = trip.get("id") or trip.get("tripId") or trip["trip"]["id"]; T = "/trips/" + tid
    for u in ("demo2", "seoyeon"):
        inv = do("demo1", "POST", T + "/invites", {"inviteeUserId": me[u]}); code = inv.get("inviteCode") or str(inv.get("inviteUrl", "")).split("/")[-1]
        do(u, "POST", f"/trip-invites/{code}/accept", label="초대 수락"); do(u, "POST", f"/trip-invites/{code}/accept", label="초대 중복 수락")
    do("demo1", "PATCH", T, {"title": "제목 변경", "legalRegionCodes": ["1111000000"]}); do("demo1", "GET", T); do("demo2", "GET", T + "/members"); do("demo2", "GET", "/notifications?size=5"); do("demo1", "GET", "/trips/nearest")
    # 일정: 버전 충돌, 순서 변경, 되돌리기
    it = lambda: do("demo1", "GET", T + "/itinerary"); ver = lambda: (lambda d: d.get("itineraryVersion", d.get("version")))(call(base, T + "/itinerary", tok["demo1"])[1])
    it()
    for n in (1, 2, 3): do("demo1", "POST", T + "/itinerary/days", {"baseVersion": ver(), "groupType": "DAY", "dayNumber": n, "date": f"2027-01-{9 + n}", "sortOrder": n})
    day = {d["dayNumber"]: d["id"] for d in it()["days"] if d.get("dayNumber")}; d1, d2 = day[1], day[2]
    do("demo1", "POST", T + "/itinerary/days", {"baseVersion": ver(), "groupType": "DAY", "dayNumber": 4, "date": "2027-01-13", "title": "추가한 날", "sortOrder": 9})
    d4 = next(d["id"] for d in it()["days"] if d.get("dayNumber") == 4)
    do("demo1", "POST", T + "/itinerary/days", {"baseVersion": ver(), "groupType": "DAY", "dayNumber": 4, "sortOrder": 10}, label="같은 날짜 번호 중복")
    for i, (n, lat, lng) in enumerate([("해운대", 35.1587, 129.1604), ("광안리", 35.1532, 129.1186), ("감천문화마을", 35.0975, 129.0106)]):
        do("demo1" if i % 2 == 0 else "demo2", "POST", T + "/itinerary/items", {"baseVersion": ver(), "itineraryDayId": d1, "sortOrder": i, "itemType": "PLACE", "place": {"provider": "KTO", "externalPlaceId": str(126000 + i)}, "placeName": n, "address": "부산", "lat": lat, "lng": lng})
    do("demo1", "POST", T + "/itinerary/items", {"baseVersion": 0, "itineraryDayId": d1, "sortOrder": 5, "itemType": "CUSTOM_PLACE", "placeName": "옛 버전"}, label="옛 버전으로 추가")
    its = [x["id"] for d in it()["days"] if d["id"] == d1 for x in d["items"]]
    do("demo1", "PATCH", f"{T}/itinerary/items/{its[0]}", {"baseVersion": ver(), "placeName": "해운대 해수욕장", "itineraryDayId": d2, "sortOrder": 0})
    do("demo1", "PUT", T + "/itinerary/order", {"baseVersion": ver(), "days": [{"dayId": d1, "sortOrder": 1, "itemOrders": [{"itemId": its[2], "sortOrder": 0}, {"itemId": its[1], "sortOrder": 1}]}, {"dayId": d2, "sortOrder": 2, "itemOrders": [{"itemId": its[0], "sortOrder": 0}]}, {"dayId": day[3], "sortOrder": 3, "itemOrders": []}, {"dayId": d4, "sortOrder": 9, "itemOrders": []}]}); it()
    do("demo1", "PATCH", f"{T}/itinerary/days/{d1}", {"baseVersion": ver(), "title": "첫날"}); do("demo1", "DELETE", f"{T}/itinerary/items/{its[1]}", {"baseVersion": ver()})
    for _ in range(3): do("demo1", "POST", T + "/collaboration/undo", {"baseVersion": ver()})
    it()
    for _ in range(4): do("demo1", "POST", T + "/collaboration/redo", {"baseVersion": ver()})
    do("demo1", "DELETE", f"{T}/itinerary/days/{d1}", {"baseVersion": ver()}, label="장소가 있는 날 삭제"); do("demo1", "DELETE", f"{T}/itinerary/days/{d4}", {"baseVersion": ver()}); it()
    # 지도 그림
    g = {"type": "Point", "coordinates": [129.16, 35.15]}
    do("demo2", "POST", T + "/map-drawings", {"baseVersion": ver(), "itineraryDayId": d1, "drawingType": "MARKER", "geometry": g, "style": {"color": "#ff0000", "width": 2.5}, "label": "만날 곳", "sortOrder": 1})
    dr = (it().get("mapDrawings") or it().get("drawings") or [{}])[0].get("id")
    if dr:
        do("demo2", "PATCH", f"{T}/map-drawings/{dr}", {"baseVersion": ver(), "label": "바꾼 이름", "geometry": g}); do("demo2", "DELETE", f"{T}/map-drawings/{dr}", {"baseVersion": ver()})
        do("demo2", "POST", T + "/collaboration/undo", {"baseVersion": ver()}); it()
    # 메모와 체크리스트
    n = do("demo1", "PUT", T + "/planning/notes", {"baseVersion": 0, "scopeType": "TRIP", "content": "공용 메모"}); do("demo2", "PUT", T + "/planning/notes", {"baseVersion": 0, "scopeType": "TRIP", "content": "동시에 만든 메모"}, label="메모 중복 생성")
    do("demo2", "PUT", T + "/planning/notes", {"baseVersion": 1, "scopeType": "TRIP", "content": "수정한 메모 😀"}); do("demo2", "PUT", T + "/planning/notes", {"baseVersion": 1, "scopeType": "TRIP", "content": "충돌"}, label="메모 버전 충돌")
    do("demo1", "PUT", T + "/planning/notes", {"baseVersion": 0, "scopeType": "DAY", "itineraryDayId": d1, "content": "하루 메모"}); do("demo1", "GET", T + "/planning/notes?scopeType=TRIP")
    if rid(n, "note"): do("demo1", "DELETE", f"{T}/planning/notes/{rid(n, 'note')}", {"baseVersion": 2}); do("demo1", "PUT", T + "/planning/notes", {"baseVersion": 0, "scopeType": "TRIP", "content": "삭제 후 다시"})
    c = do("demo1", "PUT", T + "/planning/checklists", {"scopeType": "TRIP", "title": "준비물"}); do("demo1", "PUT", T + "/planning/checklists", {"scopeType": "TRIP", "title": "준비물 2"}); C = f"{T}/planning/checklists/{rid(c, 'checklist')}"
    ci = [rid(do("demo1", "POST", C + "/items", {"content": x}), "item") for x in ("여권", "충전기", "우산")]
    for u, i, v in (("demo2", 0, True), ("demo1", 0, True), ("seoyeon", 0, True), ("demo1", 0, False), ("demo2", 1, True)): do(u, "PATCH", f"{C}/items/{ci[i]}/members/me", {"isCompleted": v})
    do("demo1", "PUT", C + "/items/order", {"itemOrders": [{"itemId": x, "sortOrder": k} for k, x in enumerate(reversed(ci))]}); do("demo1", "DELETE", f"{C}/items/{ci[1]}"); do("demo2", "GET", T + "/planning/checklists")
    # 채팅
    ms = [do(u, "POST", T + "/chat/messages", {"content": f"안녕 {u} 😀\n둘째 줄"}) for u in ("demo1", "demo2", "demo1")]; do("demo1", "DELETE", f"{T}/chat/messages/{ms[0]['id']}"); do("demo2", "GET", T + "/chat/messages?limit=2")
    # 취향, 저장, 팔로우, 설정
    for p, rx in (("126508", "LIKE"), ("126508", "SUPER_LIKE"), ("126435", "NOPE"), ("126508", "NOPE")): do("hana", "PUT", f"/places/KTO/{p}/swipe-reaction", {"reaction": rx, "source": "HOME_BACKGROUND"})
    do("hana", "GET", "/me/preferences"); do("hana", "GET", "/places/KTO/126508/swipe-reaction"); do("hana", "PUT", "/places/KTO/126435/save"); do("hana", "PUT", "/places/KTO/126435/save"); do("hana", "GET", "/me/saved-places"); do("hana", "DELETE", "/places/KTO/126435/save")
    do("demo1", "PATCH", "/me", {"displayName": "김민아2", "bio": "소개\n두 줄", "profileVisibility": "PRIVATE"}); do("hana", "DELETE", f"/users/{me['demo1']}/follow"); do("hana", "PUT", f"/users/{me['demo1']}/follow"); do("hana", "PUT", f"/users/{me['demo1']}/follow"); do("demo1", "GET", "/me/follow-requests"); do("demo1", "PUT", f"/me/follow-requests/{me['hana']}/accept"); do("demo1", "GET", f"/users/{me['demo1']}/followers")
    for x in (True, True, False): do("hana", "PATCH", "/me/footprints", {"region": "busan", "visited": x})
    do("hana", "PATCH", "/me/travel-type", {"code": "SNAP"}); do("hana", "PATCH", "/me/settings", {"marketingEmailOptIn": True, "timezone": "Asia/Seoul"}); do("hana", "PATCH", "/me/settings", {"marketingEmailOptIn": False}); do("hana", "GET", "/me/settings")
    # 커뮤니티
    p = do("demo1", "POST", "/community/posts", {"sourceTripId": tid, "baseVersion": ver(), "visibility": "PUBLIC", "title": "MySQL 여행기", "summary": "본문 " * 50, "hashtags": ["부산", "MySQL", "mysql", "부산"]})
    if p.get("id"):
        P = "/community/posts/" + p["id"]
        for u in ("demo2", "demo2", "hana"): do(u, "POST", P + "/likes")
        do("hana", "DELETE", P + "/likes"); cm = do("hana", "POST", P + "/comments", {"content": "댓글"}); do("demo1", "POST", P + "/comments", {"content": "답글", "parentCommentId": cm.get("id")}); do("hana", "DELETE", f"{P}/comments/{cm.get('id')}"); do("demo2", "GET", P + "/comments")
        do("demo1", "PATCH", P, {"title": "바꾼 제목", "hashtags": ["제주"]}); do("hana", "GET", P); do("hana", "GET", "/community/posts?hashtag=" + urllib.parse.quote("제주") + "&size=3"); do("hana", "POST", P + "/retrip"); do("demo2", "POST", "/community/reports", {"targetType": "POST", "targetId": p["id"], "reasonCode": "SPAM"}); do("demo2", "POST", "/community/reports", {"targetType": "POST", "targetId": p["id"], "reasonCode": "SPAM"}, label="신고 중복"); do("demo1", "DELETE", P); do("hana", "GET", P)
    th = do("demo1", "POST", "/community/threads", {"content": "스레드 글"}); H = f"/community/threads/{th.get('id')}"
    do("demo2", "PUT", H + "/like"); do("demo2", "PUT", H + "/like"); do("demo2", "POST", H + "/replies", {"content": "답글"}); do("hana", "GET", H); do("hana", "GET", "/community/threads"); do("hana", "GET", H + "/replies"); do("demo1", "DELETE", H)
    # 알림 읽음, 멤버 제거, 탈퇴
    do("demo2", "PATCH", "/notifications/read-all"); do("demo2", "GET", "/notifications?unreadOnly=true"); do("demo1", "DELETE", f"{T}/members/{me['seoyeon']}"); do("demo1", "DELETE", "/me"); do("demo2", "GET", T); do("demo2", "GET", T + "/members"); do("demo2", "GET", "/trips?size=50"); do("demo2", "GET", f"/users/{me['demo1']}")
    # 투표: 스티커 저장, 제출, 자동 완료, 일정 반영, 알림. 후보가 무작위라 다른 비교에 섞이지 않게 별도 여행방에서 마지막에 한다
    trip = do("demo2", "POST", "/trips", {"title": "투표 여행", "legalRegionCodes": ["2600000000"], "startDate": "2027-02-01", "endDate": "2027-02-02"}); T = "/trips/" + (trip.get("id") or trip["trip"]["id"])
    for u in ("seoyeon", "hana"):
        inv = do("demo2", "POST", T + "/invites", {"inviteeUserId": me[u]}); do(u, "POST", f"/trip-invites/{inv.get('inviteCode') or str(inv.get('inviteUrl', '')).split('/')[-1]}/accept", label="초대 수락")
    v = do("demo2", "POST", T + "/vote-sessions", {"stickerAllowance": 3, "selectionCount": 2, "candidateCount": 5, "legalRegionCodes": ["2600000000"]}); cur = do("demo2", "GET", T + "/vote-sessions/current")
    s = cur.get("session") or cur; cands = [x.get("id") or x.get("candidateId") for x in (cur.get("candidates") or s.get("candidates") or [])]; V = f"{T}/vote-sessions/{s.get('id') or s.get('sessionId')}"
    if cands:
        cands.sort()  # 후보 추첨은 무작위라 식별자만 쓴다
        log[-2:] = [(a, b, None) for a, b, _ in log[-2:]]
        for u, picks in (("demo2", [0, 1]), ("hana", [0]), ("seoyeon", [0, 2])):
            a = do(u, "PUT", V + "/my-stickers", {"placements": [{"candidateId": cands[p], "stickerCount": 2 if k == 0 else 1} for k, p in enumerate(picks)]}); b = do(u, "POST", V + "/my-submission"); log[-2:] = [(x, y, None) for x, y, _ in log[-2:]]
        r = do("hana", "GET", V + "/result"); log[-1] = (log[-1][0], log[-1][1], sorted(re.findall(r"'(?:stickerCount|totalStickerCount|rank|outcome|selected)': [^,}]+", str(r))))
        x = call(base, T + "/itinerary", tok["demo2"])[1]; log.append(("투표 결과가 일정에 반영된 장소 수", 200, sum(len(d["items"]) for d in x["days"])))
        for u in ("demo2", "hana", "seoyeon"): log.append((f"투표 알림 {u}", 200, sorted(k["type"] for k in items(call(base, "/notifications?size=10", tok[u])[1]))))
    log.append(("탈퇴한 계정 로그인", call(base, "/auth/login", body={"email": "demo1@soomgil.app", "password": PASSWORD})[0], None))
    return log

with cf.ThreadPoolExecutor(2) as pool: a, b = pool.map(run, BASES)
bad = 0
if len(a) != len(b): print("단계 수가 다름", len(a), len(b)); bad += 1
for (l1, s1, d1), (l2, s2, d2) in zip(a, b):
    found = ([f"상태 {s1} != {s2} {str(d2)[:200]}"] if s1 != s2 else []) + ([f"단계 {l1} != {l2}"] if l1 != l2 else []) + diff(d1, d2)
    if found: bad += 1; print("다름", l1); [print("   ", x) for x in found[:5]]
codes = {}
for l, s, d in a:
    codes[s] = codes.get(s, 0) + 1
    if s >= 400: print(f"  (양쪽 {s}) {l}: {str((d or {}).get('detail') or (d or {}).get('code') or d)[:110]}")
print(f"쓰기 시나리오 {len(a)}단계, 다름 {bad}건, 응답 상태 {codes}")
sys.exit(bool(bad))
