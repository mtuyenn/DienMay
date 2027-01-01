#!/bin/sh
# Kiểm tra môi trường và khởi động ứng dụng Java
set -eu
case "${SPRING_PROFILES_ACTIVE:-prod}" in
  prod|demo) ;;
  *) echo 'Image triển khai chỉ nhận prod hoặc demo; dev/test chạy bằng Maven.' >&2; exit 1 ;;
esac
case "${UPLOAD_DIR:-/app/uploads}" in
  /app/uploads|/app/uploads/*) ;;
  *) echo 'UPLOAD_DIR trong Docker phải nằm trong /app/uploads để được volume bảo vệ.' >&2; exit 1 ;;
esac
case "${PRIVATE_UPLOAD_DIR:-/app/uploads-private}" in
  /app/uploads-private|/app/uploads-private/*) ;;
  *) echo 'PRIVATE_UPLOAD_DIR trong Docker phải nằm trong /app/uploads-private để được volume bảo vệ tách biệt.' >&2; exit 1 ;;
esac
mkdir -p "${UPLOAD_DIR:-/app/uploads}" "${PRIVATE_UPLOAD_DIR:-/app/uploads-private}"
chmod 750 "${PRIVATE_UPLOAD_DIR:-/app/uploads-private}" 2>/dev/null || true
# Render/PaaS truyền cổng qua biến PORT; local Docker giữ mặc định 8081
if [ -n "${PORT:-}" ] && [ -z "${SERVER_PORT:-}" ]; then
  export SERVER_PORT="$PORT"
fi
exec java -jar /app/app.jar
