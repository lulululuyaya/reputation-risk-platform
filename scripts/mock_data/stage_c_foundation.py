#!/usr/bin/env python3
"""Shared deterministic configuration and CSV helpers for mock-data V1."""

from __future__ import annotations

import csv
import hashlib
import json
from dataclasses import dataclass, field
from datetime import datetime
from pathlib import Path
from typing import Dict, Iterable, List, Mapping, Sequence, Tuple


GENERATOR_VERSION = "simulation-data-v2"
CSV_LINE_TERMINATOR = "\r\n"
TIMESTAMP_FORMAT = "%Y-%m-%d %H:%M:%S.%f"


@dataclass(frozen=True)
class PlatformDefinition:
    identifier: int
    code: str
    name: str
    nature_code: str


PLATFORMS: Tuple[PlatformDefinition, ...] = (
    PlatformDefinition(1, "WEIBO", "新浪微博", "SOCIAL_MEDIA"),
    PlatformDefinition(2, "XIAOHONGSHU", "小红书", "LIFESTYLE_CONTENT_COMMUNITY"),
    PlatformDefinition(3, "ZHIHU", "知乎", "KNOWLEDGE_QA_COMMUNITY"),
    PlatformDefinition(4, "DOUYIN", "抖音", "SHORT_VIDEO_PLATFORM"),
    PlatformDefinition(5, "KUAISHOU", "快手", "SHORT_VIDEO_PLATFORM"),
    PlatformDefinition(6, "BAIDU_TIEBA", "百度贴吧", "FORUM_COMMUNITY"),
    PlatformDefinition(7, "HEIMAO", "黑猫投诉", "THIRD_PARTY_COMPLAINT_PLATFORM"),
    PlatformDefinition(8, "NATION_12315", "全国12315平台", "GOVERNMENT_COMPLAINT_PLATFORM"),
    PlatformDefinition(9, "DAXIANG_NEWS", "大象新闻", "COMPREHENSIVE_NEWS_MEDIA"),
    PlatformDefinition(10, "FINANCE_OBSERVER", "财经观察网", "FINANCIAL_VERTICAL_MEDIA"),
)

# The generator, CSV validator and local importer share these frozen V1
# vocabularies.  Values intentionally follow persisted-code conventions; the
# Chinese business-topic values are legacy business keys, not display labels.
PLATFORM_CODES: Tuple[str, ...] = tuple(platform.code for platform in PLATFORMS)
PUBLISHER_TYPE_CODES: Tuple[str, ...] = (
    "GENERAL_USER", "COMPLAINT_USER", "VERIFIED_INDIVIDUAL", "SELF_MEDIA_AUTHOR",
    "KOL", "JOURNALIST", "MEDIA_ORGANIZATION", "BANK_OFFICIAL_ACCOUNT",
    "OTHER_ENTERPRISE_OFFICIAL_ACCOUNT", "GOVERNMENT_OR_REGULATOR", "INDUSTRY_EXPERT",
    "LEGAL_PROFESSIONAL", "CUSTOMER_SERVICE_ACCOUNT", "MARKETING_PROMOTION_ACCOUNT",
)
BUSINESS_TOPIC_CODES: Tuple[str, ...] = (
    "信用卡年费", "信用额度", "临时额度", "分期业务", "分期手续费", "最低还款", "逾期还款", "征信记录",
    "催收管理", "协商还款", "信用卡盗刷", "资金安全", "信息泄露", "营销误导", "权益缩水", "积分兑换",
    "机场贵宾厅", "商户优惠", "信用卡申请", "风控降额", "账户冻结", "注销信用卡", "客服体验",
    "阳光生活 APP 故障", "还款到账延迟", "正向品牌宣传", "冒充银行客服诈骗", "虚假协商还款代办",
    "监管风险提示", "财经行业分析",
)
RISK_LEVEL_CODES: Tuple[str, ...] = ("LOW", "MEDIUM", "HIGH", "CRITICAL")
EVENT_STATUS_CODES: Tuple[str, ...] = (
    "NEW", "ANALYZED", "REVIEW", "ROUTED", "PROCESSING", "OBSERVING", "CLOSED", "REOPENED",
)


@dataclass(frozen=True)
class MockDataConfig:
    batch_id: str = "SUNFLOWER_MOCK_DATA_V2"
    global_seed: int = 20260720
    baseline_time: str = "2026-07-22 12:00:00.000"
    publisher_accounts_per_platform: int = 18
    publisher_count_overrides: Tuple[Tuple[str, int], ...] = field(default_factory=tuple)
    output_encoding: str = "utf-8"
    generator_version: str = GENERATOR_VERSION

    def publisher_count_for(self, platform_code: str) -> int:
        overrides = dict(self.publisher_count_overrides)
        return overrides.get(platform_code, self.publisher_accounts_per_platform)

    def baseline_datetime(self) -> datetime:
        return datetime.strptime(self.baseline_time, "%Y-%m-%d %H:%M:%S.%f")

    def canonical_json(self) -> str:
        payload = {
            "baseline_time": self.baseline_time,
            "batch_id": self.batch_id,
            "generator_version": self.generator_version,
            "global_seed": self.global_seed,
            "output_encoding": self.output_encoding,
            "publisher_accounts_per_platform": self.publisher_accounts_per_platform,
            "publisher_count_overrides": list(sorted(self.publisher_count_overrides)),
        }
        return json.dumps(payload, ensure_ascii=False, sort_keys=True, separators=(",", ":"))


def derive_seed(global_seed: int, namespace: str, business_key: str) -> int:
    material = f"{global_seed}|{namespace}|{business_key}".encode("utf-8")
    return int.from_bytes(hashlib.sha256(material).digest()[:8], byteorder="big", signed=False)


def load_config(path: Path) -> MockDataConfig:
    values: Dict[str, str] = {}
    for raw_line in path.read_text(encoding="utf-8").splitlines():
        line = raw_line.strip()
        if not line or line.startswith("#"):
            continue
        if "=" not in line:
            raise ValueError(f"Invalid configuration line: {raw_line}")
        key, value = line.split("=", 1)
        values[key.strip()] = value.strip()

    overrides: List[Tuple[str, int]] = []
    for key, value in values.items():
        if key.startswith("publisher_count."):
            overrides.append((key.removeprefix("publisher_count."), int(value)))

    return MockDataConfig(
        batch_id=values.get("batch_id", MockDataConfig.batch_id),
        global_seed=int(values.get("global_seed", MockDataConfig.global_seed)),
        baseline_time=values.get("baseline_time", MockDataConfig.baseline_time),
        publisher_accounts_per_platform=int(
            values.get("publisher_accounts_per_platform", MockDataConfig.publisher_accounts_per_platform)
        ),
        publisher_count_overrides=tuple(sorted(overrides)),
        output_encoding=values.get("output_encoding", MockDataConfig.output_encoding),
        generator_version=values.get("generator_version", GENERATOR_VERSION),
    )


def _timestamp(config: MockDataConfig) -> str:
    return config.baseline_datetime().strftime(TIMESTAMP_FORMAT)[:-3]


def generate_platform_rows(config: MockDataConfig) -> List[Dict[str, str]]:
    timestamp = _timestamp(config)
    return [
        {
            "id": str(platform.identifier),
            "platform_code": platform.code,
            "platform_name": platform.name,
            "platform_nature_code": platform.nature_code,
            "enabled": "1",
            "created_at": timestamp,
            "updated_at": timestamp,
        }
        for platform in PLATFORMS
    ]


def write_csv(path: Path, fieldnames: Sequence[str], rows: Iterable[Mapping[str, str]]) -> None:
    with path.open("w", encoding="utf-8", newline="") as output:
        writer = csv.DictWriter(
            output,
            fieldnames=fieldnames,
            extrasaction="raise",
            lineterminator=CSV_LINE_TERMINATOR,
        )
        writer.writeheader()
        writer.writerows(rows)


def sha256(path: Path) -> str:
    return hashlib.sha256(path.read_bytes()).hexdigest()
