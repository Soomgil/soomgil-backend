"""같은 데이터를 넣은 PostgreSQL 버전과 MySQL 버전 앱에 같은 조회 요청을 보내 응답을 비교한다.

사용: python compare_api.py <PostgreSQL 앱 주소> <MySQL 앱 주소> <이메일>[,...] <비밀번호>
"""
import os, concurrent.futures as cf, json, sys, urllib.error, urllib.parse, urllib.request

BASES, EMAILS, PASSWORD = sys.argv[1:3], sys.argv[3].split(","), sys.argv[4]

def call(base, path, token=None, body=None):
    req = urllib.request.Request(base + "/api/v1" + path, None if body is None else json.dumps(body).encode())
    req.add_header("Content-Type", "application/json")
    if token: req.add_header("Authorization", "Bearer " + token)
    try:
        with urllib.request.urlopen(req, timeout=60) as res: status, raw = res.status, res.read()
    except urllib.error.HTTPError as e: status, raw = e.code, e.read()
    try: return status, json.loads(raw) if raw else None
    except ValueError: return status, raw.decode("utf8", "replace")

def unordered(v):
    """목록 순서를 무시하고 비교할 때 쓴다(환경 변수 UNORDERED=1)."""
    if isinstance(v, dict): return {k: unordered(x) for k, x in v.items()}
    return sorted((unordered(x) for x in v), key=lambda x: json.dumps(x, sort_keys=True)) if isinstance(v, list) else v

def diff(a, b, at=""):
    if isinstance(a, dict) and isinstance(b, dict):
        return [d for k in sorted({*a, *b}) if k not in ("traceId", "requestId", "timestamp", "nextSeed") for d in diff(a.get(k, "<없음>"), b.get(k, "<없음>"), f"{at}.{k}")]
    if isinstance(a, list) and isinstance(b, list):
        if len(a) != len(b): return [f"{at}: 개수 {len(a)} != {len(b)}"]
        return [d for i, (x, y) in enumerate(zip(a, b)) for d in diff(x, y, f"{at}[{i}]")]
    if isinstance(a, float) and isinstance(b, float) and abs(a - b) < 1e-9: return []  # 평균 계산의 마지막 자리 반올림 차이
    return [] if a == b and type(a) == type(b) else [f"{at}: {str(a)[:70]!r} != {str(b)[:70]!r}"]

def items(body): return body if isinstance(body, list) else next((v for v in (body or {}).values() if isinstance(v, list)), [])
q = urllib.parse.quote

def paths(token):
    """첫 번째 앱의 실제 데이터에서 조회할 식별자를 고른다."""
    get = lambda p: call(BASES[0], p, token)[1]
    out = ["/me", "/me/settings", "/me/footprints", "/me/travel-type", "/me/preferences", "/me/saved-places?size=50", "/me/follow-requests",
           "/notifications?size=50", "/notifications?unreadOnly=true", "/notifications?page=1&size=3", "/onboarding/preference-survey",
           "/auth/policy-documents", "/auth/policy-documents?requiredOnly=true", "/community/reports/reasons",
           "/community/posts?size=50", "/community/posts?page=1&size=5", "/community/posts?sort=popular", "/community/posts?sort=likes,desc",
           f"/community/posts?query={q('부산')}", f"/community/posts?query=CAFE", f"/community/posts?hashtag={q('부산')}",
           "/community/threads", "/trips?size=50", "/trips?role=OWNER", "/trips?status=ACTIVE&page=1&size=2", "/trips/nearest",
           "/users?query=a&size=50", f"/users?query={q('김')}", f"/search?query={q('부산')}", f"/search?query={q('제주')}&size=5", "/search?query=museum",
           "/legal-regions?size=50", "/legal-regions?level=SIDO", f"/legal-regions?query={q('해운대')}", "/legal-regions?parentCode=2600000000&size=50",
           "/award-photos", "/award-photos?regionCode=26", "/moderation/reports", "/viewport?bbox=126.9,37.5,127.0,37.6", "/places/popular", "/places/popular?limit=30",
           "/places/region-viewport?legalRegionCode=2635000000", "/places/region-viewport?legalRegionCode=5000000000", "/places/region-viewport?legalRegionCode=1111000000"]
    for word in ["경복궁", "해수욕장", "카페", "Seoul", "%", "_", "없는장소이름", "시장 "]: out.append(f"/places/search?q={q(word)}&size=20")
    out += ["/places/search?q=" + q("공원") + "&page=3&size=20", "/places/search?bbox=126.9,37.5,127.0,37.6&size=50", "/places/search?legalRegionCode=2600000000&size=20",
            "/places/search?legalRegionCode=2635000000&size=20&page=1", "/places/search?category=" + q("관광지") + "&size=20", "/places/search?category=12&size=20",
            "/swipe/feed?limit=20&seed=a", "/swipe/feed?limit=20&seed=a&excludeRecent=true", "/swipe/feed?limit=10&legalRegionCode=2600000000&seed=b", "/swipe/feed?limit=10&category=12&seed=c"]
    places = [f"{p['provider']}/{p['externalPlaceId']}" for p in items(get("/places/popular?limit=8")) if p.get("externalPlaceId") and p.get("provider")]
    places += ["KTO/126508", "KTO/126435", "KTO/2660802", "KTO/999999999"]
    for p in places: out += [f"/places/{p}", f"/places/{p}?includeInfo=true", f"/places/{p}/swipe-reaction"]
    out.append("/swipe/tags?externalPlaceIds=" + ",".join(p.split("/")[1] for p in places))
    for post in items(get("/community/posts?size=6")): out += [f"/community/posts/{post['id']}", f"/community/posts/{post['id']}/comments"]
    for user in items(get("/users?size=5")): uid = user.get("id") or user.get("userId"); out += [f"/users/{uid}", f"/users/{uid}/followers", f"/users/{uid}/following", f"/community/posts?authorId={uid}"]
    for trip in items(get("/trips?size=50")):
        t = "/trips/" + trip["id"]
        out += [t, t + "/members", t + "/invites", t + "/itinerary", t + "/planning/notes?scopeType=TRIP", t + "/planning/checklists", t + "/planning/checklists?scopeType=TRIP",
                t + "/chat/messages?limit=50", t + "/chat/messages?offset=2&limit=3", t + "/ai/messages?limit=50", t + "/vote-sessions/current",
                t + "/preference-places?bbox=124,33,132,39", t + "/place-recommendations?bbox=126.7,37.4,127.2,37.7&centerLat=37.55&centerLng=126.98&size=20",
                t + "/place-recommendations?bbox=128.9,35.0,129.3,35.3&page=1&size=10"]
        for day in items((get(t + "/itinerary") or {}).get("days", [])):
            if day.get("id"): out += [t + f"/planning/notes?scopeType=DAY&itineraryDayId={day['id']}", t + f"/planning/checklists?scopeType=DAY&itineraryDayId={day['id']}"]
    return list(dict.fromkeys(out))

checked, bad, statuses = 0, 0, {}
for email in EMAILS:
    tokens = [call(b, "/auth/login", body={"email": email, "password": PASSWORD})[1]["accessToken"] for b in BASES]
    def one(path): return path, *[call(b, path, t) for b, t in zip(BASES, tokens)]
    with cf.ThreadPoolExecutor(4) as pool:
        for path, (s1, b1), (s2, b2) in pool.map(one, paths(tokens[0])):
            checked += 1; statuses[s1] = statuses.get(s1, 0) + 1
            found = ([f"상태 {s1} != {s2}"] if s1 != s2 else []) + diff(*(map(unordered, (b1, b2)) if os.environ.get("UNORDERED") else (b1, b2)))
            if found: bad += 1; print(f"다름 [{email.split('@')[0]}] {urllib.parse.unquote(path)}"); [print("   ", d) for d in found[:4]]
print(f"비교 {checked}건, 다름 {bad}건, 응답 상태 {statuses}")
sys.exit(bool(bad))
