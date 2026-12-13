"""TiDB(MySQL 호환) 연결. 요청마다 짧게 열고 닫는다(서버리스 TiDB는 유휴 연결을 끊음)."""
from contextlib import contextmanager

import pymysql
import pymysql.cursors

from .config import TIDB, TIDB_CA


def _open():
    return pymysql.connect(
        **TIDB,
        charset="utf8mb4",
        cursorclass=pymysql.cursors.DictCursor,
        ssl={"ca": TIDB_CA},
        ssl_verify_cert=True,
        ssl_verify_identity=True,
        autocommit=True,
        # 타임아웃이 없으면 서버리스 TiDB가 연결을 끊었을 때 ~30초 매달려 Spring 타임아웃(30초)에 먼저 걸림
        connect_timeout=5,
        read_timeout=15,
        write_timeout=15,
        # 마감일 비교(CURDATE)를 한국 날짜 기준으로 — TiDB 기본은 UTC라 KST 00~09시에 마감 지난 공고가 보였음
        init_command="SET time_zone = '+09:00'",
    )


@contextmanager
def connect():
    try:
        conn = _open()
    except pymysql.err.OperationalError:  # 서버리스 TiDB의 일시적 연결 끊김 → 1회만 재시도
        conn = _open()
    try:
        yield conn
    finally:
        conn.close()


def to_vec(v: list[float]) -> str:
    """TiDB VECTOR 리터럴 '[0.1,0.2,...]'"""
    return "[" + ",".join(f"{x:.7f}" for x in v) + "]"
