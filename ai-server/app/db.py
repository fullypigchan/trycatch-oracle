"""TiDB(MySQL 호환) 연결. 요청마다 짧게 열고 닫는다(서버리스 TiDB는 유휴 연결을 끊음)."""
from contextlib import contextmanager

import pymysql
import pymysql.cursors

from .config import TIDB, TIDB_CA


@contextmanager
def connect():
    conn = pymysql.connect(
        **TIDB,
        charset="utf8mb4",
        cursorclass=pymysql.cursors.DictCursor,
        ssl={"ca": TIDB_CA},
        ssl_verify_cert=True,
        ssl_verify_identity=True,
        autocommit=True,
    )
    try:
        yield conn
    finally:
        conn.close()


def to_vec(v: list[float]) -> str:
    """TiDB VECTOR 리터럴 '[0.1,0.2,...]'"""
    return "[" + ",".join(f"{x:.7f}" for x in v) + "]"
