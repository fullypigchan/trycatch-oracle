#!/bin/bash
# Oracle Cloud A1 (Ubuntu 24.04 ARM) 최초 1회 서버 준비 스크립트
# 사용: ssh ubuntu@<IP> 'bash -s' < deploy/bootstrap.sh
set -euo pipefail

echo "== 1) 스왑 4GB (Gradle 빌드 시 메모리 여유)"
if ! swapon --show | grep -q /swapfile; then
  sudo fallocate -l 4G /swapfile && sudo chmod 600 /swapfile
  sudo mkswap /swapfile >/dev/null && sudo swapon /swapfile
  echo '/swapfile none swap sw 0 0' | sudo tee -a /etc/fstab >/dev/null
fi

echo "== 2) 타임존"
sudo timedatectl set-timezone Asia/Seoul

echo "== 3) Docker 엔진 + compose 플러그인"
if ! command -v docker >/dev/null; then
  curl -fsSL https://get.docker.com | sudo sh
  sudo usermod -aG docker ubuntu
fi

echo "== 4) OS 방화벽: 오라클 Ubuntu 이미지는 iptables가 22번 외 기본 차단 → 80/443 허용"
for port in 80 443; do
  sudo iptables -C INPUT -p tcp --dport $port -m state --state NEW -j ACCEPT 2>/dev/null \
    || sudo iptables -I INPUT 6 -p tcp --dport $port -m state --state NEW -j ACCEPT
done
sudo apt-get install -y -qq iptables-persistent >/dev/null 2>&1 || true
sudo netfilter-persistent save >/dev/null 2>&1 || true

echo "== 5) 코드 내려받기"
[ -d ~/trycatch-oracle ] || git clone -q https://github.com/fullypigchan/trycatch-oracle.git ~/trycatch-oracle

echo "완료. 다음: deploy/server.vars 를 서버에 올린 뒤 'DOMAIN=<도메인> docker compose up -d --build'"
