-- 취향 수집에서 반응 없이 넘긴 여행지. 취향 점수에는 쓰지 않고, 처음 보는 여행지를 먼저 보여 줄 때만 쓴다.
CREATE TABLE preference.user_place_views (
	user_id BINARY(16) NOT NULL,
	provider varchar(40) NOT NULL,
	external_place_id varchar(120) NOT NULL,
	viewed_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
	PRIMARY KEY (user_id, provider, external_place_id),
 INDEX idx_user_views_recent (user_id, provider, viewed_at DESC)
);
