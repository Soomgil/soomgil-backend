-- 도메인별 데이터베이스(예: auth, trip)를 Flyway가 만들 수 있도록 앱 계정에 권한을 준다.
-- 컨테이너의 데이터 폴더가 비어 있을 때 한 번만 실행된다. 앱 계정 이름을 바꾸면 여기도 함께 바꾼다.
GRANT ALL PRIVILEGES ON `ai`.* TO 'soomgil'@'%';
GRANT ALL PRIVILEGES ON `auth`.* TO 'soomgil'@'%';
GRANT ALL PRIVILEGES ON `chat`.* TO 'soomgil'@'%';
GRANT ALL PRIVILEGES ON `collab`.* TO 'soomgil'@'%';
GRANT ALL PRIVILEGES ON `community`.* TO 'soomgil'@'%';
GRANT ALL PRIVILEGES ON `geo`.* TO 'soomgil'@'%';
GRANT ALL PRIVILEGES ON `itinerary`.* TO 'soomgil'@'%';
GRANT ALL PRIVILEGES ON `media`.* TO 'soomgil'@'%';
GRANT ALL PRIVILEGES ON `notification`.* TO 'soomgil'@'%';
GRANT ALL PRIVILEGES ON `ops`.* TO 'soomgil'@'%';
GRANT ALL PRIVILEGES ON `planning`.* TO 'soomgil'@'%';
GRANT ALL PRIVILEGES ON `preference`.* TO 'soomgil'@'%';
GRANT ALL PRIVILEGES ON `social`.* TO 'soomgil'@'%';
GRANT ALL PRIVILEGES ON `tourism_source`.* TO 'soomgil'@'%';
GRANT ALL PRIVILEGES ON `trip`.* TO 'soomgil'@'%';
GRANT ALL PRIVILEGES ON `voting`.* TO 'soomgil'@'%';
