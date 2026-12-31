#!/usr/bin/env bash
# EC2에서 root로 실행된다. GitHub Actions가 SSM Run Command로 호출한다.
# 사용법: deploy.sh <ECR 이미지 URI>
set -euo pipefail

IMAGE="$1"
REGION="ap-northeast-2"
# AWS에 이미 만든 리소스라 이전 서비스명을 그대로 사용한다.
PARAM_PATH="/pinkbird/prod"
DIR="$(cd "$(dirname "$0")" && pwd)"
APP="piyo-app"
CADDY="piyo-caddy"
NETWORK="piyo"
ENV_FILE="$DIR/.env"
FAILURE_LOG="$DIR/last-failure.log"
# 헬스체크를 통과한 앱과 Caddy의 컨테이너 ID를 기록한다.
VERIFIED_FILE="$DIR/verified"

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

# 컨테이너가 있을 때만 삭제한다. 삭제에 실패하면 실패를 반환한다.
drop() { ! exists "$1" || docker rm -f "$1" >/dev/null; }

# 현재 앱과 Caddy의 컨테이너 ID를 출력한다. 하나라도 없으면 실패한다.
current_ids() { docker container inspect -f '{{.Id}}' "$APP" "$CADDY" 2>/dev/null; }

# 현재 앱과 Caddy가 모두 지난 배포에서 헬스체크를 통과한 컨테이너인지 확인한다.
current_verified() {
  local ids
  ids="$(current_ids)" && [[ -f "$VERIFIED_FILE" && "$ids" == "$(<"$VERIFIED_FILE")" ]]
}

# HTTP 200과 result.status=UP을 모두 만족할 때까지 최대 2분 기다린다. 사용법: healthy <curl 인자...>
healthy() {
  local deadline=$((SECONDS + 120)) response
  until response="$(curl -sS --max-time 2 -w '\n%{http_code}' "$@" 2>/dev/null)" &&
    [[ "${response##*$'\n'}" == 200 ]] &&
    grep -Eq '"result"[[:space:]]*:[[:space:]]*\{[[:space:]]*"status"[[:space:]]*:[[:space:]]*"UP"' <<<"$response"; do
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
    drop "$1"
  elif exists "$1"; then
    docker stop "$1" && docker rename "$1" "$1-prev"
  fi
}

# 이번 배포에서 바꾼 것만 되돌린다. 사용법: restore_previous <컨테이너> <새로 만들었으면 true>
restore_previous() {
  if exists "$1-prev"; then
    # 하나가 실패해도 나머지 컨테이너는 계속 복구한다.
    { drop "$1" && docker rename "$1-prev" "$1" && docker start "$1"; } || echo "$1 복구 실패"
  elif [[ "$2" == true ]]; then
    drop "$1" || echo "$1 삭제 실패"
  elif exists "$1"; then
    # 아직 교체하지 않은 컨테이너다. 멈추기만 했을 수 있으므로 다시 시작한다.
    docker start "$1" || echo "$1 재시작 실패"
  fi
}

app_created=false
caddy_created=false

start_app() {
  docker create --name "$APP" --network "$NETWORK" --restart unless-stopped \
    -p 127.0.0.1:8080:8080 --env-file "$ENV_FILE" -e SPRING_PROFILES_ACTIVE=prod \
    --log-opt max-size=10m --log-opt max-file=5 "$IMAGE" &&
    app_created=true &&
    docker start "$APP"
}

# 롤백할 때 이전 설정까지 돌아오도록 Caddyfile을 컨테이너 안에 복사한다.
start_caddy() {
  docker create --name "$CADDY" --network "$NETWORK" --restart unless-stopped \
    -p 80:80 -p 443:443 -e SITE_ADDRESS="${site_address:-:80}" -v piyo-caddy-data:/data \
    --log-opt max-size=10m --log-opt max-file=5 caddy:2-alpine &&
    caddy_created=true &&
    docker cp "$DIR/Caddyfile" "$CADDY:/etc/caddy/Caddyfile" &&
    docker start "$CADDY"
}

rollback() {
  echo "$1"
  # 공개 저장소의 Actions 로그에 DB 주소 등이 남지 않도록 서버 파일에만 저장한다.
  for name in "$APP" "$CADDY"; do
    echo "== $name"
    docker logs --tail 500 "$name" 2>&1 || true
  done >"$FAILURE_LOG" || echo "실패 로그를 저장하지 못했습니다."
  echo "컨테이너 로그: 서버의 $FAILURE_LOG"

  restore_previous "$APP" "$app_created"
  restore_previous "$CADDY" "$caddy_created"
  if ! exists "$APP" && ! exists "$CADDY"; then
    echo "되돌릴 이전 버전이 없습니다. 원인을 고친 뒤 CD를 다시 실행하세요."
  elif exists "$APP" && exists "$CADDY" && app_healthy && proxy_healthy; then
    echo "이전 버전이 정상 동작합니다."
  else
    echo "이전 버전을 완전히 복구하지 못했습니다. 서버를 직접 확인해야 합니다."
  fi
  exit 1
}

# 배포 성공 후 이전 컨테이너와 이 앱의 이전 이미지를 지운다. 실패해도 배포 결과는 바꾸지 않는다.
cleanup() {
  local image
  drop "$APP-prev" || echo "정리 경고: $APP-prev 삭제 실패"
  drop "$CADDY-prev" || echo "정리 경고: $CADDY-prev 삭제 실패"
  for image in $(docker images --format '{{.Repository}}:{{.Tag}}' "${IMAGE%:*}"); do
    [[ "$image" == "$IMAGE" || "$image" == *"<none>" ]] ||
      docker rmi "$image" >/dev/null || echo "정리 경고: 이전 이미지 삭제 실패"
  done
  docker image prune -f >/dev/null || echo "정리 경고: 태그 없는 이미지 삭제 실패"
}

# 지난 배포는 성공했지만 정리만 실패했다면, 오래된 -prev를 지워 현재 버전을 롤백 대상으로 삼는다.
if current_verified; then
  { drop "$APP-prev" && drop "$CADDY-prev"; } ||
    { echo "이전 컨테이너를 정리하지 못해 배포를 시작하지 않았습니다."; exit 1; }
fi

# 앱과 Caddy 모두 새 버전 확인이 끝날 때까지 이전 컨테이너를 남겨둔다.
{ keep_previous "$APP" && keep_previous "$CADDY"; } || rollback "이전 컨테이너 보관 실패."
{ start_app && app_healthy; } || rollback "새 버전 기동 실패."
{ start_caddy && proxy_healthy; } || rollback "Caddy 기동 또는 프록시 헬스체크 실패."

# 이 기록이 없으면 다음 배포가 정상인 현재 버전을 검증되지 않은 것으로 오인하므로 실패로 처리한다.
{ current_ids >"$VERIFIED_FILE.tmp" && mv "$VERIFIED_FILE.tmp" "$VERIFIED_FILE"; } ||
  rollback "검증 기록 저장 실패."
echo "배포 성공: $IMAGE"
cleanup
