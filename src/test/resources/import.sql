-- H2의 기본 문자열 비교는 대소문자를 구분한다. MySQL의 닉네임 전용 대소문자 무시 설정을 재현한다.
ALTER TABLE participant ALTER COLUMN nickname VARCHAR_IGNORECASE(6) NOT NULL;
