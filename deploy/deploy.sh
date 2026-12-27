#!/usr/bin/env bash
# EC2에서 root로 실행된다. GitHub Actions가 SSM Run Command로 호출한다.
# 사용법: deploy.sh <ECR 이미지 URI>
set -euo pipefail

IMAGE="$1"
REGION="ap-northeast-2"
PARAM_PATH="/pinkbird/prod"
DIR="$(cd "$(dirname "$0")" && pwd)"
APP="pinkbird-app"
CADDY="pinkbird-caddy"
NETWORK="pinkbird"
ENV_FILE="$DIR/.env"
FAILURE_LOG="$DIR/last-failure.log"

umask 077
rm -f "$FAILURE_LOG"
params="$(aws ssm get-parameters-by-path --region "$REGION" --path "$PARAM_PATH" \
  --with-decryption --query 'Parameters[].[Name,Value]' --output text)"
while IFS=$'\t' read -r name value; do
  printf '%s=%s\n' "${name##*/}" "$value"
done <<<"$params" >"$ENV_FILE"

for key in DB_URL DB_USERNAME DB_PASSWORD; do
  grep -q "^$key=." "$ENV_FILE" || { echo "Parameter Store에 $PARAM_PATH/$key 값이 없습니다."; exit 1; }
done

aws ecr get-login-password --region "$REGION" |
  docker login --username AWS --password-stdin "${IMAGE%%/*}"
docker pull "$IMAGE"

# SITE_ADDRESS가 도메인이면 Caddy가 HTTPS 인증서를 자동 발급하고, 없으면 HTTP(80)로 동작한다.
site_address="$(sed -n 's/^SITE_ADDRESS=//p' "$ENV_FILE")"
# 실행 중인 서버를 건드리기 전에 Caddy 설정 오류를 먼저 걸러낸다.
docker run --rm -e SITE_ADDRESS="${site_address:-:80}" \
  -v "$DIR/Caddyfile:/etc/caddy/Caddyfile:ro" caddy:2-alpine \
  caddy validate --config /etc/caddy/Caddyfile

docker network inspect "$NETWORK" >/dev/null 2>&1 || docker network create "$NETWORK"

exists() { docker container inspect "$1" >/dev/null 2>&1; }

# 최대 2분 동안 정상 응답을 기다린다. 사용법: healthy <curl 인자...>
healthy() {
  local deadline=$((SECONDS + 120))
  until curl -fsS --max-time 2 "$@" >/dev/null 2>&1; do
    ((SECONDS < deadline)) || return 1
    sleep 2
  done
}

app_healthy() { healthy http://127.0.0.1:8080/api/health; }

# 롤백한 뒤에는 이전 주소로 확인하도록, 현재 Caddy 컨테이너에 설정된 주소를 읽는다.
proxy_healthy() {
  local address
  address="$(docker inspect -f '{{range .Config.Env}}{{println .}}{{end}}' "$CADDY" | sed -n 's/^SITE_ADDRESS=//p')"
  if [[ "$address" == :80 ]]; then
    healthy http://127.0.0.1/api/health
  else
    healthy --resolve "$address:443:127.0.0.1" "https://$address/api/health"
  fi
}

# 컨테이너를 멈추고 롤백용(-prev)으로 보관한다.
keep_previous() {
  if exists "$1-prev"; then
    # 지난 배포가 중간에 끊긴 경우다. 검증되지 않은 컨테이너를 버리고 정상이던 -prev를 지킨다.
    docker rm -f "$1" >/dev/null 2>&1 || true
  elif exists "$1"; then
    docker stop "$1"
    docker rename "$1" "$1-prev"
  fi
}

restore_previous() {
  docker rm -f "$1" >/dev/null 2>&1 || true
  if exists "$1-prev"; then
    # 하나가 실패해도 나머지 컨테이너는 계속 복구한다.
    { docker rename "$1-prev" "$1" && docker start "$1"; } || echo "$1 복구 실패"
  fi
}

start_app() {
  docker run -d --name "$APP" --network "$NETWORK" --restart unless-stopped \
    -p 127.0.0.1:8080:8080 --env-file "$ENV_FILE" -e SPRING_PROFILES_ACTIVE=prod \
    --log-opt max-size=10m --log-opt max-file=5 "$IMAGE"
}

# 롤백할 때 이전 설정까지 돌아오도록 Caddyfile을 컨테이너 안에 복사한다.
start_caddy() {
  docker create --name "$CADDY" --network "$NETWORK" --restart unless-stopped \
    -p 80:80 -p 443:443 -e SITE_ADDRESS="${site_address:-:80}" -v pinkbird-caddy-data:/data \
    --log-opt max-size=10m --log-opt max-file=5 caddy:2-alpine &&
    docker cp "$DIR/Caddyfile" "$CADDY:/etc/caddy/Caddyfile" &&
    docker start "$CADDY"
}

rollback() {
  # 공개 저장소의 Actions 로그에 DB 주소 등이 남지 않도록 서버 파일에만 저장한다.
  for name in "$APP" "$CADDY"; do
    echo "== $name"
    docker logs --tail 500 "$name" 2>&1 || true
  done >"$FAILURE_LOG"
  echo "$1 서버의 ${FAILURE_LOG}를 확인하세요."

  if ! exists "$APP-prev"; then
    echo "되돌릴 이전 버전이 없습니다."
  fi
  restore_previous "$APP"
  restore_previous "$CADDY"
  if exists "$APP" && exists "$CADDY"; then
    if app_healthy && proxy_healthy; then
      echo "이전 버전으로 되돌렸습니다."
    else
      echo "이전 버전도 응답하지 않습니다. 서버를 직접 확인해야 합니다."
    fi
  fi
  exit 1
}

# 앱과 Caddy 모두 새 버전 확인이 끝날 때까지 이전 컨테이너를 남겨둔다.
keep_previous "$APP"
keep_previous "$CADDY"

{ start_app && app_healthy; } || rollback "새 버전 기동 실패."
{ start_caddy && proxy_healthy; } || rollback "Caddy 기동 또는 프록시 헬스체크 실패."
echo "배포 성공: $IMAGE"

docker rm -f "$APP-prev" "$CADDY-prev" >/dev/null 2>&1 || true
docker image prune -af >/dev/null
