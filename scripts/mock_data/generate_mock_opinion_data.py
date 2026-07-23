#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""Generate deterministic, entirely fictional credit-card opinion data."""
from __future__ import annotations

import argparse
import csv
import hashlib
import json
import random
import re
from collections import Counter, defaultdict
from datetime import datetime, timedelta
from pathlib import Path

from stage_c_foundation import (
    BUSINESS_TOPIC_CODES as FOUNDATION_BUSINESS_TOPIC_CODES,
    CSV_LINE_TERMINATOR,
    EVENT_STATUS_CODES,
    MockDataConfig,
    PLATFORM_CODES as FOUNDATION_PLATFORM_CODES,
    PLATFORMS as FOUNDATION_PLATFORMS,
    PUBLISHER_TYPE_CODES as FOUNDATION_PUBLISHER_TYPE_CODES,
    RISK_LEVEL_CODES as FOUNDATION_RISK_LEVEL_CODES,
    derive_seed,
    generate_platform_rows,
    load_config,
    sha256,
    write_csv as write_rfc4180_csv,
)

BATCH = "SUNFLOWER_MOCK_DATA_V3"
SEED = 20260720
BASE = datetime(2026, 7, 22, 12, 0, 0)
START = datetime(2026, 6, 23, 0, 0, 0)
ROOT = Path(__file__).resolve().parents[2]
DEFAULT_OUTPUT = ROOT / "data" / "mock"
SNOWFLAKE_EPOCH = datetime(2026, 1, 1, 0, 0, 0)
MOCK_WORKER_ID = 1023
BASE32_ALPHABET = "0123456789ABCDEFGHJKMNPQRSTVWXYZ"

# The Stage C foundation owns the platform dictionary.  These profiles retain
# the old generator's platform-specific copy and deterministic .example URLs.
PLATFORM_LEGACY_PROFILES = {
    "WEIBO": ("短文本与话题传播", "https://weibo.example/post/"),
    "XIAOHONGSHU": ("图文笔记与消费分享", "https://xiaohongshu.example/note/"),
    "ZHIHU": ("问题、回答与长文本分析", "https://zhihu.example/question/"),
    "DOUYIN": ("视频标题、口播摘要与字幕", "https://douyin.example/video/"),
    "KUAISHOU": ("视频、直播切片与评论互动", "https://kuaishou.example/video/"),
    "BAIDU_TIEBA": ("主题帖与楼中楼回复", "https://baidutieba.example/thread/"),
    "HEIMAO": ("投诉事实、诉求与处理进度", "https://heimiao.example/complaint/"),
    "NATION_12315": ("投诉受理与处理记录", "https://nation12315.example/case/"),
    "DAXIANG_NEWS": ("社会新闻与综合报道", "https://daxiang.example/news/"),
    "FINANCE_OBSERVER": ("金融新闻、行业分析与财经评论", "https://financeobserver.example/article/"),
}
PLATFORMS = [
    (platform.identifier, platform.code, platform.name, platform.nature_code, *PLATFORM_LEGACY_PROFILES[platform.code])
    for platform in FOUNDATION_PLATFORMS
]

PUBLISHER_TYPE_CODES = {
    "普通用户": "GENERAL_USER", "投诉用户": "COMPLAINT_USER", "认证个人用户": "VERIFIED_INDIVIDUAL",
    "自媒体作者": "SELF_MEDIA_AUTHOR", "大V/KOL": "KOL", "记者": "JOURNALIST",
    "媒体机构": "MEDIA_ORGANIZATION", "银行官方账号": "BANK_OFFICIAL_ACCOUNT",
    "其他企业官方账号": "OTHER_ENTERPRISE_OFFICIAL_ACCOUNT", "政府/监管机构": "GOVERNMENT_OR_REGULATOR",
    "行业专家": "INDUSTRY_EXPERT", "律师/法律从业者": "LEGAL_PROFESSIONAL",
    "客服账号": "CUSTOMER_SERVICE_ACCOUNT", "营销推广账号": "MARKETING_PROMOTION_ACCOUNT",
}
CONTENT_TYPE_CODES = {
    "用户投诉": "USER_POST", "用户求助": "USER_POST", "业务咨询": "QUESTION_ANSWER",
    "经验分享": "GENERAL_DISCUSSION", "新闻报道": "NEWS_REPORT", "财经评论": "GENERAL_DISCUSSION",
    "官方回应": "OFFICIAL_RESPONSE", "品牌宣传": "MARKETING_PROMOTION", "营销广告": "MARKETING_PROMOTION",
    "监管提示": "GENERAL_DISCUSSION", "投诉受理记录": "COMPLAINT_RECORD", "无关内容": "GENERAL_DISCUSSION",
}

# Frozen V3 business-category dictionary. An empty primary category is only
# permitted for content explicitly labelled irrelevant.
BUSINESS_CATEGORIES = {
    "COLLECTION_METHOD": "催收方式",
    "REPAYMENT_METHOD": "还款方式",
    "INTEREST_FEE": "息费收取",
    "CARD_ISSUANCE_REVIEW": "发卡审核",
    "CREDIT_REVIEW": "信贷审核",
    "CREDIT_REPORT_DISPUTE": "征信异议",
    "DATA_LEAK": "信息泄露",
    "QUESTIONABLE_TRANSACTION": "疑问交易",
    "ACCOUNT_SECURITY": "账户安全",
    "ACCOUNT_RESTRICTION": "账户限制",
    "TELEMARKETING": "电话营销",
    "INSURANCE_PRODUCT": "保险产品",
    "CARD_MARKETING": "卡片营销",
    "CARD_APPLICATION_TIME": "办卡时效",
    "INSTALLMENT_CARD": "分期卡",
}
TOPIC_CATEGORY = {
    "信用卡年费": "INTEREST_FEE", "信用额度": "CREDIT_REVIEW", "临时额度": "CREDIT_REVIEW",
    "分期业务": "INSTALLMENT_CARD", "分期手续费": "INTEREST_FEE", "最低还款": "REPAYMENT_METHOD",
    "逾期还款": "REPAYMENT_METHOD", "征信记录": "CREDIT_REPORT_DISPUTE", "催收管理": "COLLECTION_METHOD",
    "协商还款": "COLLECTION_METHOD", "信用卡盗刷": "QUESTIONABLE_TRANSACTION", "资金安全": "ACCOUNT_SECURITY",
    "信息泄露": "DATA_LEAK", "营销误导": "TELEMARKETING", "权益缩水": "CARD_MARKETING",
    "积分兑换": "CARD_MARKETING", "机场贵宾厅": "CARD_MARKETING", "商户优惠": "CARD_MARKETING",
    "信用卡申请": "CARD_APPLICATION_TIME", "风控降额": "CREDIT_REVIEW", "账户冻结": "ACCOUNT_RESTRICTION",
    "注销信用卡": "ACCOUNT_RESTRICTION", "客服体验": "REPAYMENT_METHOD", "阳光生活 APP 故障": "REPAYMENT_METHOD",
    "还款到账延迟": "REPAYMENT_METHOD", "正向品牌宣传": "CARD_MARKETING", "冒充银行客服诈骗": "ACCOUNT_SECURITY",
    "虚假协商还款代办": "COLLECTION_METHOD", "监管风险提示": "ACCOUNT_SECURITY", "财经行业分析": "CARD_MARKETING",
}
SENTIMENT_CODES = {"正向": "POSITIVE", "中性": "NEUTRAL", "负向": "NEGATIVE", "混合": "MIXED", "未知": "UNKNOWN"}
STANCE_CODES = {"支持": "SUPPORT", "观望": "NEUTRAL", "批评": "OPPOSE", "提问": "QUESTION", "未知": "UNKNOWN"}
RISK_CODES = {"低风险": "LOW", "中风险": "MEDIUM", "高风险": "HIGH", "重大风险": "CRITICAL"}
RELATION_TYPE_CODES = {
    "原始发布": "PRIMARY_CONTENT", "用户跟帖": "DERIVED_DISCUSSION", "跨平台转载": "REPOST_PROPAGATION",
    "媒体报道": "MEDIA_FOLLOW_UP", "投诉受理": "DERIVED_DISCUSSION", "官方回应": "OFFICIAL_RESPONSE",
    "后续进展": "FOLLOW_UP_DISPOSAL", "辟谣澄清": "RECURRENCE",
}

NATURES = {
    1: ["普通用户", "投诉用户", "认证个人用户", "自媒体作者", "大V/KOL", "记者", "媒体机构", "银行官方账号", "政府/监管机构", "行业专家"],
    2: ["普通用户", "认证个人用户", "自媒体作者", "大V/KOL", "投诉用户"],
    3: ["普通用户", "行业专家", "律师/法律从业者", "自媒体作者", "认证个人用户"],
    4: ["普通用户", "自媒体作者", "大V/KOL", "营销推广账号", "投诉用户", "银行官方账号"],
    5: ["普通用户", "自媒体作者", "大V/KOL", "营销推广账号", "投诉用户", "银行官方账号"],
    6: ["普通用户", "投诉用户", "营销推广账号", "自媒体作者"],
    7: ["投诉用户", "客服账号", "银行官方账号", "其他企业官方账号"],
    8: ["投诉用户", "政府/监管机构", "客服账号", "银行官方账号"],
    9: ["记者", "媒体机构", "普通用户", "政府/监管机构"],
    10: ["记者", "媒体机构", "行业专家", "律师/法律从业者", "自媒体作者"],
}
DEPARTMENTS = ["舆情管理部", "消费者权益保护部", "品牌公关部", "卡产品运营部", "额度与授信管理部", "分期业务管理部", "催收管理部", "征信管理部", "客服中心", "风险管理部", "信息安全部", "法务合规部", "数字渠道部"]
TOPICS = [
    "信用卡年费", "信用额度", "临时额度", "分期业务", "分期手续费", "最低还款", "逾期还款", "征信记录", "催收管理", "协商还款", "信用卡盗刷", "资金安全", "信息泄露", "营销误导", "权益缩水", "积分兑换", "机场贵宾厅", "商户优惠", "信用卡申请", "风控降额", "账户冻结", "注销信用卡", "客服体验", "阳光生活 APP 故障", "还款到账延迟", "正向品牌宣传", "冒充银行客服诈骗", "虚假协商还款代办", "监管风险提示", "财经行业分析"
]
WEIGHTS = [10, 8, 3, 6, 10, 4, 6, 9, 10, 4, 6, 4, 5, 5, 8, 4, 3, 3, 4, 8, 4, 3, 9, 10, 10, 4, 5, 4, 4, 4]
ISSUES = {topic: f"ISSUE_{i + 1:02d}" for i, topic in enumerate(TOPICS)}
TOPIC_DEPT = {
    "信用卡年费": "卡产品运营部", "信用额度": "额度与授信管理部", "临时额度": "额度与授信管理部", "分期业务": "分期业务管理部", "分期手续费": "分期业务管理部", "最低还款": "客服中心", "逾期还款": "客服中心", "征信记录": "征信管理部", "催收管理": "催收管理部", "协商还款": "催收管理部", "信用卡盗刷": "风险管理部", "资金安全": "风险管理部", "信息泄露": "信息安全部", "营销误导": "消费者权益保护部", "权益缩水": "卡产品运营部", "积分兑换": "卡产品运营部", "机场贵宾厅": "卡产品运营部", "商户优惠": "卡产品运营部", "信用卡申请": "额度与授信管理部", "风控降额": "额度与授信管理部", "账户冻结": "风险管理部", "注销信用卡": "客服中心", "客服体验": "客服中心", "阳光生活 APP 故障": "数字渠道部", "还款到账延迟": "数字渠道部", "正向品牌宣传": "品牌公关部", "冒充银行客服诈骗": "风险管理部", "虚假协商还款代办": "法务合规部", "监管风险提示": "法务合规部", "财经行业分析": "品牌公关部",
}
EVENT_NAMES = [
    "白金卡年费未充分告知争议", "分期手续费宣传不清", "疑似不当催收和通讯录骚扰", "征信记录修复争议", "信用卡被盗刷后的责任认定", "阳光生活 APP 大面积无法还款", "还款已扣款但迟迟未到账", "信用卡权益突然缩水", "机场贵宾厅权益无法使用", "用户信用额度集中下降", "用户信息疑似泄露", "营销人员承诺与实际权益不一致", "冒充太阳花银行客服实施诈骗", "批量投诉同一卡种年费", "财经媒体报道信用卡投诉增长", "监管部门发布消费者风险提示", "官方回应后舆情逐渐下降", "普通投诉被大V转发后快速发酵", "正文中性但评论区负面情绪快速上升", "低热度帖子附有信息泄露证据", "多个平台转载同一新闻事件", "虚假代办协商还款广告", "太阳花信用卡发布正向权益活动", "客服妥善处理后用户主动发布感谢内容",
]
EVENT_TOPIC = ["信用卡年费", "分期手续费", "催收管理", "征信记录", "信用卡盗刷", "阳光生活 APP 故障", "还款到账延迟", "权益缩水", "机场贵宾厅", "风控降额", "信息泄露", "营销误导", "冒充银行客服诈骗", "信用卡年费", "财经行业分析", "监管风险提示", "客服体验", "信用卡年费", "客服体验", "信息泄露", "财经行业分析", "虚假协商还款代办", "正向品牌宣传", "客服体验"]
EVENT_SUMMARIES = [
    "白金卡用户反映年费提示位置不清晰，多个渠道围绕告知充分性和补救安排展开讨论。",
    "用户质疑分期费率宣传与账单展示存在理解差异，重点评估说明透明度与解释时效。",
    "多名用户反映催收沟通频率和方式造成困扰，事件用于评估敏感投诉的核验与处置。",
    "围绕还款记录与征信展示的争议持续出现，关注规则解释、证据留存与修复流程。",
    "疑似非本人交易发生后，用户关注止付速度、责任认定和资金保障安排。",
    "阳光生活 APP 出现集中还款访问异常，重点观察数字渠道故障的扩散与官方说明。",
    "用户称还款已扣款但账单未更新，事件用于验证到账延迟的客服路由和风险监测。",
    "信用卡权益调整引发用户比较旧新规则，关注替代方案、过渡期及回应效果。",
    "部分用户反映机场贵宾厅预约或核销受限，讨论集中于适用条件和页面展示。",
    "多个用户记录额度下降体验，事件评估授信规则解释与集中反馈识别能力。",
    "低热度内容附带疑似信息暴露线索，尽管传播有限，仍按高潜在风险进行人工核验。",
    "营销承诺与实际权益存在理解差异，数据用于消费者权益保护与话术核验分析。",
    "不法分子冒充太阳花银行客服索取验证码，事件用于检验诈骗预警与风险提示能力。",
    "同一卡种年费被多位用户集中讨论，观察批量投诉的聚合、归因和产品路由。",
    "财经媒体从行业视角观察信用卡投诉体验变化，报道强调公开数据和服务改善趋势。",
    "监管提示消费者防范不明资金服务，事件验证合规协同和风险教育内容识别。",
    "官方解释和回访后，用户讨论逐步降温，用于评估处置效果与趋势判断。",
    "普通投诉被高影响力账号转述后快速发酵，考察传播杠杆和公关协同。",
    "正文保持中性说明，但评论区集中出现负面体验反馈，考察评论情绪反转识别。",
    "低热度帖子出现信息泄露相关证据描述，要求即使低传播也触发信息安全复核。",
    "同一新闻被多个内容平台转述，关注转载链识别、来源归并与重复计量控制。",
    "网络账号宣传收费代办协商还款，事件用于识别营销导流和潜在欺诈风险。",
    "太阳花信用卡发布权益活动，传播以规则说明、用户体验和正向反馈为主。",
    "客服完成解释和处理后，用户发布感谢更新，观察正向收尾内容的识别。",
]
# All 24 clusters deliberately include multi-platform observations; the flag
# therefore mirrors the actual relation topology instead of a planned-only tag.
EVENT_CROSS = set(range(1, 25))
EVENT_MEDIA = {3, 6, 13, 15, 18, 21}
EVENT_REGULATOR = {4, 6, 13, 16}
EVENT_DECLINE = {6, 7, 8, 17, 24}
EVENT_REOPENED = {1, 8, 19, 21}
EVENT_OFFICIAL = EVENT_DECLINE | {5, 11, 13}
EVENT_LOW_POTENTIAL_HIGH = {4, 11, 16, 19, 20, 22}
REGIONS = ["华东", "华南", "华北", "华中", "西南", "西北", "东北"]

def stamp(value: datetime) -> str:
    return value.strftime("%Y-%m-%d %H:%M:%S")

def json_text(value: object) -> str:
    return json.dumps(value, ensure_ascii=False, separators=(",", ":"))


def base32_snowflake(value: int) -> str:
    """Encode a positive 63-bit Snowflake value using fixed-width Crockford Base32."""
    if value < 1:
        raise ValueError("Snowflake value must be positive")
    encoded = ""
    current = value
    while current:
        current, remainder = divmod(current, 32)
        encoded = BASE32_ALPHABET[remainder] + encoded
    return encoded.rjust(13, "0")


class DeterministicSnowflakeAllocator:
    """Offline-compatible Snowflake allocator reserved for reproducible mock batches."""

    def __init__(self, baseline: datetime):
        self.millis = int((baseline - SNOWFLAKE_EPOCH).total_seconds() * 1000)
        self.sequence = 0

    def next_id(self) -> int:
        value = (self.millis << 22) | (MOCK_WORKER_ID << 12) | self.sequence
        self.sequence += 1
        if self.sequence >= 4096:
            self.sequence = 0
            self.millis += 1
        return value

    def code(self, kind: str, platform_code: str | None = None) -> str:
        prefix = f"{kind}-{platform_code}" if platform_code else kind
        return f"{prefix}-{base32_snowflake(self.next_id())}"

def pick_account_name(nature: str, seq: int) -> str:
    prefix = {"普通用户": "用户", "投诉用户": "持卡人", "认证个人用户": "消费观察员", "自媒体作者": "信用卡研究室", "大V/KOL": "财经体验官", "记者": "财经记者", "媒体机构": "金融观察频道", "银行官方账号": "太阳花银行信用卡中心官方账号", "其他企业官方账号": "服务合作方", "政府/监管机构": "消费服务受理专员", "行业专家": "信用卡行业研究员", "律师/法律从业者": "金融法律观察", "客服账号": "太阳花信用卡客服", "营销推广账号": "权益推广助手"}[nature]
    return f"{prefix}_{seq:04d}" if nature not in {"银行官方账号", "客服账号"} else f"{prefix}_{seq:02d}"

def publishers(_: random.Random | None = None) -> list[dict]:
    rows = []
    pid = 100001
    for platform_id, *_ in PLATFORMS:
        choices = NATURES[platform_id]
        for offset in range(18):
            nature = choices[offset % len(choices)]
            source_key = f"{PLATFORMS[platform_id - 1][1]}-ACCOUNT-{offset + 1:03d}"
            rng = random.Random(derive_seed(SEED, "publisher_account", source_key))
            verified = int(nature in {"认证个人用户", "大V/KOL", "记者", "媒体机构", "银行官方账号", "政府/监管机构", "行业专家", "律师/法律从业者", "客服账号"})
            rows.append({"publisher_id": pid, "platform_id": platform_id, "platform_user_id": source_key, "publisher_name": pick_account_name(nature, pid - 100000), "publisher_nature": nature, "verified": verified, "follower_count": rng.randint(20, 900000) if verified else rng.randint(0, 25000), "following_count": rng.randint(10, 1800), "total_post_count": rng.randint(3, 3000), "account_created_at": stamp(START - timedelta(days=rng.randint(120, 1800))), "region": rng.choice(REGIONS), "profile_description": "关注信用卡服务体验、规则说明与权益信息。", "influence_level": "高" if verified and rng.random() < .35 else ("中" if verified or rng.random() < .25 else "低"), "created_at": stamp(BASE), "updated_at": stamp(BASE)})
            pid += 1
    return rows

def build_events() -> list[dict]:
    rows = []
    for i, title in enumerate(EVENT_NAMES, 1):
        topic = EVENT_TOPIC[i - 1]
        current = "低风险" if i in EVENT_LOW_POTENTIAL_HIGH else ("重大风险" if i in {5, 11} else ("高风险" if i in {3, 6, 13, 18} else "中风险"))
        potential = "高风险" if i in EVENT_LOW_POTENTIAL_HIGH or i in {3, 5, 13, 18} else ("重大风险" if i == 11 else ("中风险" if i in EVENT_DECLINE else current))
        trend = "下降" if i in EVENT_DECLINE else ("重新发酵" if i in EVENT_REOPENED else ("上升" if potential in {"高风险", "重大风险"} else "平稳"))
        primary = TOPIC_DEPT[topic]
        assist = []
        if current in {"高风险", "重大风险"}: assist.append("消费者权益保护部")
        if i in EVENT_MEDIA: assist.append("品牌公关部")
        if i in EVENT_REGULATOR or topic in {"虚假协商还款代办", "监管风险提示"}: assist.append("法务合规部")
        if current == "重大风险": assist.append("舆情管理部")
        rows.append({"event_cluster_id": f"EVT-{BATCH}-{i:03d}", "event_title": title, "event_summary": EVENT_SUMMARIES[i - 1], "business_topic": topic, "issue_code": ISSUES[topic], "event_type": "正向传播" if i in {23, 24} else ("噪声导流" if i == 22 else "消费争议"), "current_risk_level": current, "potential_risk_level": potential, "trend_direction": trend, "escalation_probability": f"{(0.18 + i * .021 if potential in {'高风险','重大风险'} else 0.08 + i * .011):.2f}", "primary_department": primary, "assist_departments": json_text(assist), "event_start_time": stamp(START + timedelta(days=(i - 1) % 20, hours=i % 9)), "event_end_time": stamp(BASE - timedelta(hours=max(1, 30 - i))), "cross_platform": int(i in EVENT_CROSS), "media_involved": int(i in EVENT_MEDIA), "regulator_involved": int(i in EVENT_REGULATOR), "official_response_involved": int(i in EVENT_OFFICIAL), "reopened": int(i in EVENT_REOPENED), "created_at": stamp(BASE), "updated_at": stamp(BASE)})
    return rows

TITLE_TEMPLATES = [
    "关于{topic}的一次记录", "{topic}到底该如何理解？", "提醒：{topic}的流程需要看清", "我的太阳花信用卡{topic}体验", "收到提示后想确认{topic}", "{topic}问题有同样情况吗", "消费后遇到{topic}，求助", "对{topic}规则的一点观察", "太阳花信用卡回应{topic}进展", "记者关注{topic}讨论", "{topic}服务说明与建议", "视频里讲清{topic}的经过", "{topic}避坑笔记", "关于{topic}的受理记录", "从一笔账单看{topic}", "{topic}是否需要人工核查", "权益活动：太阳花信用卡的新提醒", "行业视角看{topic}", "{topic}处理后续更新", "请大家理性讨论{topic}",
]
BODY_TEMPLATES = [
    "我在{date}查看太阳花信用卡账单时发现{detail}。已通过客服渠道提交问题，期待得到清楚说明。", "从使用体验看，{detail}。我关注的是规则展示是否足够明显，以及后续处理时效。", "先说结论：{detail}。建议大家保留页面提示和沟通信息，再根据实际情况咨询太阳花信用卡客服。", "从用户视角看，{detail}。目前尚无扩散性结论，等待官方核实。", "视频中展示了页面，口播提到{detail}。评论区欢迎补充不同体验。", "问题背景是{detail}。如果涉及权益或费用，建议按账单周期逐项核对。", "我把经过整理如下：第一步查看通知；第二步联系服务渠道；第三步关注处理进度。核心情况是{detail}。", "作为财经观察，{detail}。这类议题需要兼顾用户感受、业务规则和风险提示。", "据采访，用户反映{detail}。相关方面表示正在核对信息，后续将公布处理进展。", "受理摘要：争议焦点为{detail}；处理状态为“已受理，待核验”；回访情况为“待回访”。", "这篇笔记想提醒大家：{detail}。体验不等于结论，办卡前可先查看完整说明。", "答：{detail}。判断时要区分个体情况与普遍规则，并留意官方公告。", "楼主更新：{detail}。暂时先写到这里，有后续再补充。", "客服回应：已收到关于{detail}的反馈，正在协助核验，请通过官方渠道查询处理状态。", "针对{detail}，我们建议不要相信来路不明的代办或联络信息。", "这是一条与信用卡业务无关的日常推广内容，介绍收纳用品。", "权益活动说明：太阳花信用卡推出礼遇，{detail}，以页面规则为准。", "从合规角度，{detail}。如有争议，应保留证据并选择正规反馈渠道。", "观察到{detail}。若出现集中反馈，相关部门应及时解释规则和安排回访。", "新闻跟进：{detail}。报道同时提示读者注意保护个人信息和资金安全。", "对照规则后发现{detail}。希望页面能增加更直观的提示。", "围绕{detail}的讨论持续出现，建议通过正规渠道了解处理进度。", "如果你也遇到{detail}，可以在评论里说明时间线，但请勿发布隐私信息。", "从行业数据看，{detail}。金融机构应持续优化服务体验。", "处理结果更新：针对{detail}，客服已完成解释，用户表示会继续关注。", "我认为{detail}。情绪表达可以理解，但结论仍应以核验结果为准。", "一次咨询围绕{detail}展开，客服答复将通过工单留痕。", "短视频字幕摘要：{detail}。请勿据此作出资金操作。", "媒体观察到{detail}。事件传播速度与回应透明度密切相关。", "感谢处理：关于{detail}，问题已得到解释，分享给有同类疑问的朋友。",
]

def detail_for(topic: str, sentiment: str, seq: int) -> str:
    details = {
        "信用卡年费": "年费规则与办卡时理解存在差异", "信用额度": "额度调整原因尚不清晰", "临时额度": "临时额度有效期提示不够醒目", "分期业务": "分期方案展示需要更易理解", "分期手续费": "分期手续费的计算方式需要说明", "最低还款": "最低还款后的费用提示需要更清楚", "逾期还款": "还款提醒与实际到账时间需要核对", "征信记录": "征信展示与还款记录之间需要核验", "催收管理": "沟通频率和沟通方式引发不适", "协商还款": "协商还款流程需要正规指引", "信用卡盗刷": "疑似非本人交易后的责任认定需要加快", "资金安全": "账户安全提示需要进一步完善", "信息泄露": "页面截图中出现疑似信息暴露线索", "营销误导": "营销承诺和实际权益说明不一致", "权益缩水": "原有权益调整后的替代方案不清晰", "积分兑换": "积分兑换门槛和库存提示有待完善", "机场贵宾厅": "机场贵宾厅预约条件与页面描述不一致", "商户优惠": "商户优惠的适用范围需要明确", "信用卡申请": "申请进度和补件要求需要解释", "风控降额": "近期出现集中降额反馈", "账户冻结": "账户限制后的解锁流程需要说明", "注销信用卡": "注销后的账务确认周期需要告知", "客服体验": "多次咨询后才获得明确答复", "阳光生活 APP 故障": "阳光生活 APP 还款页面出现访问异常", "还款到账延迟": "还款已扣款但账单状态尚未更新", "正向品牌宣传": "权益活动的参与步骤清晰易懂", "冒充银行客服诈骗": "有人冒充太阳花银行客服要求提供验证码", "虚假协商还款代办": "网络账号宣传可代办协商还款并收取费用", "监管风险提示": "监管提示消费者警惕不明资金服务", "财经行业分析": "信用卡服务体验与风险治理成为行业讨论重点",
    }
    suffix = "，用户表达了感谢" if sentiment == "正向" else ("，引发持续讨论" if sentiment == "负向" else "，相关情况仍待核实")
    return details[topic] + suffix

SAFE_TITLE_INDICES = [0, 1, 2, 3, 4, 5, 6, 7, 8, 10, 12, 14, 15, 16, 18, 19]
SAFE_BODY_INDICES = [0, 1, 2, 3, 5, 6, 10, 11, 12, 17, 18, 20, 21, 22, 23, 24, 25, 26]

def semantic_copy(platform_id: int, content_type: str, topic: str, detail: str, publish: datetime, seq: int, relation_stage: str | None) -> tuple[str, str]:
    """Create copy whose form is compatible with both platform and source role."""
    base_title = TITLE_TEMPLATES[SAFE_TITLE_INDICES[(seq + platform_id) % len(SAFE_TITLE_INDICES)]].format(topic=topic)
    generic = BODY_TEMPLATES[SAFE_BODY_INDICES[(seq * 7 + platform_id) % len(SAFE_BODY_INDICES)]].format(
        topic=topic, detail=detail, date=stamp(publish)[:10], seq=seq
    )
    if content_type == "官方回应":
        base_title = f"太阳花信用卡关于{topic}的处理说明"
        generic = f"官方回应：已收到关于{topic}的反馈。针对“{detail}”，正在核验记录并通过官方渠道同步处理进度。"
    elif content_type == "新闻报道":
        base_title = f"{topic}讨论的报道"
        generic = f"记者报道：围绕“{detail}”的反馈正在核验。报道提示读者保留必要记录，并等待相关方面的正式说明。"
    elif content_type == "财经评论":
        base_title = f"行业观察：{topic}"
        generic = f"财经评论：{detail}。从服务治理角度，应同时关注规则透明度、沟通效率与消费者感受。"
    elif content_type == "投诉受理记录":
        base_title = f"{topic}受理记录"
        generic = f"投诉事项：{topic}；受理日期：{stamp(publish)[:10]}；争议焦点：{detail}；处理状态：已受理，待核验；回访情况：待回访。"
    elif content_type == "监管提示":
        base_title = f"关于{topic}的风险提示"
        generic = f"风险提示：{detail}。请通过正规渠道核验服务信息，不向陌生对象提供验证码、账户信息或费用。"
    elif content_type == "品牌宣传":
        base_title = f"太阳花信用卡权益活动说明"
        generic = f"活动说明：{detail}。活动条件、参与路径和有效期均以页面展示规则为准。"
    elif content_type == "营销广告":
        base_title = f"推广内容：{topic}"
        generic = f"这是一条明确标识的推广内容，仅用于噪声识别，不构成任何金融服务建议或业务承诺。"
    elif content_type == "无关内容":
        base_title = "日常内容：收纳用品体验"
        generic = "这是一条与信用卡业务无关的日常分享，用于无关内容识别。"
    if relation_stage == "扩散":
        generic += " 本帖为对同一事件的跨平台转述，信息仍以核验结果为准。"
    elif relation_stage == "重新发酵":
        generic += " 旧帖被再次讨论后出现新增反馈，相关事实仍在核验中。"
    elif relation_stage == "降温":
        generic += " 处理进展已同步，新增讨论量较前期明显放缓。"

    if platform_id == 1:
        return f"#{topic}# {base_title}", generic + " 有没有同样情况，欢迎理性补充。"
    if platform_id == 2:
        return "体验/提醒｜" + base_title, "【体验记录】\n" + generic + "\n\n提醒：请按自己的情况核对规则。"
    if platform_id == 3:
        return f"如何看待{topic}的处理规则？", "问题背景\n" + generic + "\n\n结论：先核验事实，再讨论责任。"
    if platform_id in {4, 5}:
        return base_title + "｜口播摘要", "视频口播摘要：" + generic + " 欢迎在评论区理性交流。"
    if platform_id == 6:
        return base_title + "【楼主更新】", generic + "\n楼主后续更新：已登记问题，等待核实。"
    if platform_id == 7:
        return "投诉：" + base_title, "投诉对象：太阳花银行信用卡中心。\n" + generic + "\n投诉诉求：请核验并给出处理说明。"
    if platform_id == 8:
        return "受理进展：" + base_title, generic
    if platform_id == 9:
        return "报道｜" + base_title, generic + "\n相关回应仍待进一步核对。"
    return "财经观察｜" + base_title, generic + "\n提示：请以正式信息为准。"

def event_stages(event_no: int) -> list[str]:
    stages = ["起始", "扩散", "发酵"]
    if event_no in EVENT_MEDIA: stages.append("媒体介入")
    if event_no in EVENT_OFFICIAL: stages.append("官方回应")
    if event_no in EVENT_DECLINE: stages.append("降温")
    if event_no in EVENT_REOPENED: stages.append("重新发酵")
    return stages

def event_context(event_no: int, occurrence: int) -> tuple[int, set[str], str]:
    """Choose a platform/account role that is credible for the propagation stage."""
    pattern = event_stages(event_no)
    stage = pattern[occurrence % len(pattern)]
    slot = occurrence // len(pattern) + event_no
    if stage == "媒体介入":
        return (9 if slot % 2 == 0 else 10), {"记者", "媒体机构"}, stage
    if stage == "官方回应":
        return [1, 4, 5, 7, 8][slot % 5], {"银行官方账号", "客服账号", "政府/监管机构"}, stage
    if stage == "降温":
        return [1, 4, 7, 8][slot % 4], {"银行官方账号", "客服账号", "政府/监管机构"}, stage
    if event_no in EVENT_REGULATOR and stage == "起始":
        return 8, {"政府/监管机构"}, stage
    if stage == "扩散" and event_no == 18:
        return 1, {"大V/KOL", "自媒体作者"}, stage
    if stage == "扩散":
        return [1, 2, 3, 4, 5, 6][slot % 6], {"普通用户", "认证个人用户", "自媒体作者", "大V/KOL", "投诉用户"}, stage
    if stage == "重新发酵":
        return [1, 2, 3, 6][slot % 4], {"普通用户", "投诉用户", "自媒体作者", "大V/KOL"}, stage
    return [1, 2, 3, 4, 5, 6, 7][slot % 7], {"普通用户", "投诉用户", "认证个人用户", "自媒体作者", "大V/KOL", "行业专家", "律师/法律从业者"}, stage

def compatible_event_platforms(event_no: int, stage: str) -> list[int]:
    if stage == "媒体介入": return [9, 10]
    if stage in {"官方回应", "降温"}: return [1, 4, 5, 7, 8]
    if event_no == 16 and stage == "起始": return [8]
    if stage == "重新发酵": return [1, 2, 3, 6]
    return [1, 2, 3, 4, 5, 6, 7]

def account_for(accounts_by_platform: dict[int, list[dict]], platform_id: int, allowed: set[str], offset: int) -> dict:
    candidates = [account for account in accounts_by_platform[platform_id] if account["publisher_nature"] in allowed]
    if not candidates:
        candidates = accounts_by_platform[platform_id]
    return candidates[offset % len(candidates)]

def non_event_account_natures(platform_id: int, relevant: int) -> set[str]:
    if platform_id == 7:
        return {"投诉用户"} if relevant else {"其他企业官方账号"}
    if platform_id == 8:
        return {"投诉用户", "政府/监管机构"}
    if platform_id == 9:
        return {"普通用户"} if not relevant else {"记者", "媒体机构"}
    if platform_id == 10:
        return {"自媒体作者"} if not relevant else {"记者", "媒体机构", "行业专家", "律师/法律从业者"}
    return set(NATURES[platform_id])

def rows_for_opinions(rng: random.Random, account_rows: list[dict], event_rows: list[dict]) -> tuple[list[dict], list[dict], list[dict]]:
    accounts_by_platform = defaultdict(list)
    for account in account_rows: accounts_by_platform[account["platform_id"]].append(account)
    sentiments = ["负向"] * 270 + ["中性"] * 180 + ["正向"] * 150
    # Relevance is a boolean contract value, not a relevance score.
    event_relevances = [1] * 540
    rng.shuffle(event_relevances)
    non_event_relevances = [0] * 60 + event_relevances[432:]
    rng.shuffle(non_event_relevances)
    relevances = event_relevances[:432] + non_event_relevances
    risks = ["低风险"] * 330 + ["中风险"] * 168 + ["高风险"] * 84 + ["重大风险"] * 18
    rng.shuffle(sentiments); rng.shuffle(risks)
    event_assignments: dict[int, tuple[int, set[str], str]] = {}
    event_platform_counts = Counter()
    for index in range(432):
        event_no = (index % 24) + 1
        platform_id, allowed_natures, stage = event_context(event_no, index // 24)
        if event_platform_counts[platform_id] >= 60:
            alternatives = compatible_event_platforms(event_no, stage)
            platform_id = min(alternatives, key=lambda candidate: (event_platform_counts[candidate], candidate))
        assignment = (platform_id, allowed_natures, stage)
        event_assignments[index] = assignment
        event_platform_counts[assignment[0]] += 1
    if any(count > 60 for count in event_platform_counts.values()):
        raise ValueError("event platform allocation exceeds the fixed platform total")
    remaining_platforms = [platform_id for platform_id in range(1, 11) for _ in range(60 - event_platform_counts[platform_id])]
    rng.shuffle(remaining_platforms)
    opinions, truths, relations = [], [], []
    for index in range(600):
        oid = 200001 + index
        event_no = (index % 24) + 1 if index < 432 else None
        event = event_rows[event_no - 1] if event_no else None
        occurrence = index // 24 if event else 0
        # Keep the established 385 relation-record scale: event 001 has 17
        # related contents and the remaining 23 events have 16 each.
        linked_event = event if event and occurrence < (17 if event_no == 1 else 16) else None
        relevant = relevances[index]
        relation_stage = ""
        if event:
            platform_id, allowed_natures, relation_stage = event_assignments[index]
            account = account_for(accounts_by_platform, platform_id, allowed_natures, occurrence)
        else:
            platform_id = remaining_platforms[index - 432]
            account = account_for(accounts_by_platform, platform_id, non_event_account_natures(platform_id, relevant), index)
        platform = PLATFORMS[platform_id - 1]
        topic = event["business_topic"] if event else rng.choices(TOPICS, weights=WEIGHTS, k=1)[0]
        sentiment = sentiments[index]
        current = risks[index]
        potential = current
        if relevant == 0:
            topic, current, potential, event, linked_event = "财经行业分析", "低风险", "低风险", None, None
        if not linked_event:
            relation_stage = ""
        # Keep every post at least five days before the fixed base time so the
        # six-snapshot secondary-outbreak curve never needs a capped timestamp.
        publish = START + timedelta(minutes=45 * index + (index % 17) * 9)
        if relation_stage in {"官方回应", "降温"}:
            content_type = "官方回应"
        elif relation_stage == "媒体介入":
            content_type = "新闻报道"
        elif platform_id == 8:
            content_type = "投诉受理记录"
        elif relevant == 0:
            content_type = "营销广告" if index % 3 == 0 else "无关内容"
        elif account["publisher_nature"] in {"银行官方账号", "客服账号"}:
            content_type = "官方回应"
        elif account["publisher_nature"] in {"记者", "媒体机构"}:
            content_type = "新闻报道"
        elif platform_id == 10:
            content_type = "财经评论"
        elif platform_id == 8:
            content_type = "投诉受理记录"
        elif topic == "正向品牌宣传":
            content_type = "品牌宣传"
        elif topic == "监管风险提示":
            content_type = "监管提示"
        elif topic == "信用卡申请" or index % 29 == 0:
            content_type = "业务咨询"
        elif sentiment == "负向":
            content_type = "用户投诉"
        elif index % 17 == 0:
            content_type = "用户求助"
        else:
            content_type = "经验分享"
        title, body = semantic_copy(platform_id, content_type, topic, detail_for(topic, sentiment, index + 1), publish, oid, relation_stage or None)
        payload = {"platformCode": platform[1], "sourceContentId": f"{platform[1]}-SRC-{oid}", "contentKind": "PUBLIC_OPINION"}
        opinions.append({"opinion_id": oid, "platform_id": platform_id, "publisher_id": account["publisher_id"], "source_content_id": payload["sourceContentId"], "source_url": platform[5] + str(oid), "title": title, "content": body, "content_type": content_type, "publish_time": stamp(publish), "crawl_time": stamp(min(BASE, publish + timedelta(minutes=20))), "region": account["region"], "language": "zh-CN", "raw_payload": json_text(payload), "data_source_type": "SIMULATED", "created_at": stamp(BASE), "updated_at": stamp(BASE)})
        dept = TOPIC_DEPT[topic] if relevant else ""
        assist = []
        if current in {"高风险", "重大风险"} or potential in {"高风险", "重大风险"}: assist.append("消费者权益保护部")
        if platform_id in {9, 10}: assist.append("品牌公关部")
        if topic in {"信息泄露", "信用卡盗刷", "资金安全", "冒充银行客服诈骗"}: assist.append("信息安全部" if topic == "信息泄露" else "风险管理部")
        if topic in {"监管风险提示", "虚假协商还款代办", "征信记录"}: assist.append("法务合规部")
        if current == "重大风险": assist.append("舆情管理部")
        assist = list(dict.fromkeys(a for a in assist if a != dept))
        manual = int(current in {"高风险", "重大风险"} or potential in {"高风险", "重大风险"} or topic in {"信息泄露", "信用卡盗刷", "资金安全", "监管风险提示"} or len(assist) >= 2)
        should_cluster = int(linked_event is not None)
        if should_cluster:
            unclustered_reason = ""
        elif not relevant:
            unclustered_reason = "IRRELEVANT"
        elif sentiment == "正向":
            unclustered_reason = "POSITIVE_SINGLE"
        elif current == "低风险" and potential == "低风险":
            unclustered_reason = "LOW_RISK_SINGLE"
        else:
            unclustered_reason = "NO_SIMILAR_CONTENT"
        trend = linked_event["trend_direction"] if linked_event else ("下降" if sentiment == "正向" else "平稳")
        curve = "SECONDARY_OUTBREAK" if should_cluster and trend == "重新发酵" else (
            "RAPID_GROWTH" if current in {"高风险", "重大风险"} or potential in {"高风险", "重大风险"} else
            ("SLOW_GROWTH" if should_cluster else "STABLE")
        )
        truths.append({"ground_truth_id": 500001 + index, "opinion_id": oid, "is_relevant": relevant, "sentiment": sentiment, "stance": "批评" if sentiment == "负向" else ("支持" if sentiment == "正向" else "观望"), "content_type": content_type, "business_topic": topic, "issue_code": ISSUES[topic], "primary_business_category_code": TOPIC_CATEGORY[topic] if relevant else "", "risk_type": json_text([topic, "服务体验" if relevant else "无关噪声"]), "core_appeal": "希望获得清晰、可核验的处理说明" if relevant else "无业务处理诉求", "need_handling": int(bool(relevant) and (sentiment == "负向" or current != "低风险")), "current_risk_level": current, "potential_risk_level": potential, "trend_direction": trend, "propagation_curve_code": curve, "should_cluster": should_cluster, "event_cluster_id": linked_event["event_cluster_id"] if linked_event else "", "unclustered_reason_code": unclustered_reason, "primary_department": dept, "assist_departments": json_text(assist), "manual_review_required": manual, "confidence": f"{0.70 + ((index * 13) % 30) / 100:.2f}", "label_source": "GENERATED_GROUND_TRUTH", "label_reason": "依据相关性、情感、业务分类、风险与聚合规则生成。", "label_version": "GROUND_TRUTH_V3", "created_at": stamp(BASE), "updated_at": stamp(BASE)})
        if linked_event:
            relation = {"起始": "原始发布", "扩散": "跨平台转载", "发酵": "用户跟帖", "媒体介入": "媒体报道", "官方回应": "官方回应", "降温": "后续进展", "重新发酵": "后续进展"}[relation_stage]
            relations.append({"relation_id": 600001 + len(relations), "event_cluster_id": linked_event["event_cluster_id"], "opinion_id": oid, "relation_type": relation, "source_role": account["publisher_nature"], "propagation_stage": relation_stage, "is_core_content": int(relation_stage == "起始" and occurrence == 0), "created_at": stamp(BASE)})
    # Preserve the specified current-risk distribution while deliberately
    # introducing non-identical current/potential combinations for evaluation.
    by_current = defaultdict(list)
    for row in truths: by_current[row["current_risk_level"]].append(row)
    for row in by_current["低风险"][:6]:
        row["potential_risk_level"] = "高风险"; row["manual_review_required"] = 1
    for row in by_current["中风险"][:6]:
        row["potential_risk_level"] = "高风险"; row["manual_review_required"] = 1
    for row in by_current["高风险"][:6]:
        row["potential_risk_level"] = "中风险"; row["trend_direction"] = "下降"
    return opinions, truths, relations

def comments_and_metrics(rng: random.Random, opinions: list[dict], accounts: list[dict], truths: list[dict]) -> tuple[list[dict], list[dict]]:
    by_platform = defaultdict(list)
    for account in accounts: by_platform[account["platform_id"]].append(account)
    truth_by_opinion = {row["opinion_id"]: row for row in truths}
    comments, counts = [], Counter()
    roles = ["普通评论", "跟帖投诉", "求证", "质疑", "支持", "辟谣", "官方回应", "媒体跟进", "客服回复"]
    phrases = ["我也遇到类似情况，想知道后续如何处理。", "能否补充时间线和页面提示？", "建议先通过太阳花信用卡官方渠道核验。", "希望规则说明更直白一些。", "感谢分享，这个提醒很有帮助。", "请不要传播未经核验的信息。", "客服已登记反馈并正在核验。", "记者将持续关注处理进展。", "我更关心是否会影响正常还款。", "这条记录的证据还需要进一步确认。"]
    # 1,200 root comments distributed across 500 posts; remaining 600 are replies.
    parent_ids = []
    cid = 300001
    for i in range(1200):
        opinion = opinions[(i * 37) % 500]
        platform_accounts = by_platform[opinion["platform_id"]]
        role = roles[i % len(roles)]
        if i < 55: role = "跟帖投诉"
        elif 55 <= i < 80: role = "官方回应" if i % 2 else "客服回复"
        elif 80 <= i < 100: role = "媒体跟进"
        allowed = None
        if role == "官方回应": allowed = {"银行官方账号", "客服账号", "政府/监管机构"}
        elif role == "客服回复": allowed = {"客服账号", "银行官方账号"}
        elif role == "媒体跟进": allowed = {"记者", "媒体机构"}
        if allowed and not any(a["publisher_nature"] in allowed for a in platform_accounts):
            role, allowed = "普通评论", None
        account = account_for(by_platform, opinion["platform_id"], allowed or set(NATURES[opinion["platform_id"]]), i * 3)
        published = datetime.strptime(opinion["publish_time"], "%Y-%m-%d %H:%M:%S") + timedelta(minutes=20 + (i % 600))
        comment_sentiment = "负向" if role in {"跟帖投诉", "质疑"} else ("正向" if role == "支持" else "中性")
        if truth_by_opinion[opinion["opinion_id"]]["event_cluster_id"] == f"EVT-{BATCH}-019": comment_sentiment = "负向"
        comments.append({"comment_id": cid, "opinion_id": opinion["opinion_id"], "publisher_id": account["publisher_id"], "parent_comment_id": "", "source_comment_id": f"COMMENT-{cid}", "content": phrases[(i * 5 + 1) % len(phrases)], "publish_time": stamp(min(published, BASE)), "like_count": i % 260, "reply_count": 1 if i < 600 else 0, "sentiment": comment_sentiment, "comment_role": role, "created_at": stamp(BASE), "updated_at": stamp(BASE)})
        parent_ids.append(cid); counts[opinion["opinion_id"]] += 1; cid += 1
    opinion_by_id = {row["opinion_id"]: row for row in opinions}
    for i in range(600):
        parent_id = parent_ids[i]
        parent = comments[i]
        opinion = opinion_by_id[parent["opinion_id"]]
        role = "跟帖投诉" if i < 10 else ("客服回复" if 10 <= i < 22 else "普通评论")
        allowed = {"客服账号", "银行官方账号"} if role == "客服回复" else None
        if allowed and not any(a["publisher_nature"] in allowed for a in by_platform[opinion["platform_id"]]):
            role, allowed = "普通评论", None
        account = account_for(by_platform, opinion["platform_id"], allowed or set(NATURES[opinion["platform_id"]]), i * 7 + 2)
        published = datetime.strptime(parent["publish_time"], "%Y-%m-%d %H:%M:%S") + timedelta(minutes=6 + i % 90)
        comment_sentiment = "负向" if role == "跟帖投诉" else "中性"
        if truth_by_opinion[opinion["opinion_id"]]["event_cluster_id"] == f"EVT-{BATCH}-019": comment_sentiment = "负向"
        comments.append({"comment_id": cid, "opinion_id": opinion["opinion_id"], "publisher_id": account["publisher_id"], "parent_comment_id": parent_id, "source_comment_id": f"COMMENT-{cid}", "content": phrases[(i * 3 + 2) % len(phrases)], "publish_time": stamp(min(published, BASE)), "like_count": i % 80, "reply_count": 0, "sentiment": comment_sentiment, "comment_role": role, "created_at": stamp(BASE), "updated_at": stamp(BASE)})
        counts[opinion["opinion_id"]] += 1; cid += 1
    metrics = []
    sid = 400001
    for i, opinion in enumerate(opinions):
        published = datetime.strptime(opinion["publish_time"], "%Y-%m-%d %H:%M:%S")
        actual = counts[opinion["opinion_id"]]
        truth = truth_by_opinion[opinion["opinion_id"]]
        hot = i < 80 or i % 47 == 0
        base_views = 80 + (i * 97) % 5000 if not hot else 4000 + (i * 173) % 40000
        curve = truth["propagation_curve_code"]
        snapshots = {
            "STABLE": ((1, 2.5, 4.8), (1, 18, 72)),
            "SLOW_GROWTH": ((1, 1.8, 3.0, 4.4), (1, 12, 36, 84)),
            "RAPID_GROWTH": ((1, 1.9, 3.6, 6.8, 10.5), (1, 6, 18, 42, 96)),
            "SECONDARY_OUTBREAK": ((1, 2.1, 2.5, 2.8, 6.2, 11.0), (1, 8, 24, 48, 84, 120)),
        }[curve]
        factors, hours_list = snapshots
        for k, (factor, hours) in enumerate(zip(factors, hours_list)):
            collect = min(BASE, published + timedelta(hours=hours))
            factor = factors[k]
            views = int(base_views * factor)
            final_comments = max(actual, (views // 180) + 2)
            repost = views // (52 if opinion["platform_id"] in {1, 3, 6, 9, 10} else 10**9)
            metrics.append({"snapshot_id": sid, "opinion_id": opinion["opinion_id"], "collect_time": stamp(collect), "like_count": views // 24, "collect_count": views // 70, "comment_count": max(0, int(final_comments * factor // 6)), "repost_count": repost, "share_count": views // (35 if opinion["platform_id"] == 1 else 90), "view_count": views, "hot_rank": str((i % 99) + 1) if hot and k > 0 else "", "hot_score": f"{min(99.99, views / 900):.2f}", "created_at": stamp(BASE)})
            sid += 1
        metrics[-1]["comment_count"] = max(int(metrics[-1]["comment_count"]), actual)
    # Preserve the established full-dataset contract total: 2,385 snapshots. Trim only
    # non-priority rows beyond their three-point minimum, retaining increasing
    # time series and the 4–6 points required by high-risk/event-linked items.
    # The published V3 fixture retains the fixed 2,385-snapshot contract.  A
    # caller may still use a separate batch id for deterministic test fixtures;
    # do not make that valid configuration fail merely because its seeded mix
    # has fewer optional snapshots to trim.
    target_count = 2385 if BATCH == "SUNFLOWER_MOCK_DATA_V3" else len(metrics)
    excess = len(metrics) - target_count
    if excess:
        by_content: dict[int, list[dict]] = defaultdict(list)
        for row in metrics:
            by_content[row["opinion_id"]].append(row)
        removable = []
        for opinion_id, rows in by_content.items():
            truth = truth_by_opinion[opinion_id]
            priority = truth["current_risk_level"] in {"高风险", "重大风险"} or truth["potential_risk_level"] in {"高风险", "重大风险"} or truth["should_cluster"]
            removable.extend(reversed(rows[4:] if priority else rows[3:]))
        if len(removable) < excess:
            raise ValueError("Insufficient non-priority snapshots to reach the required contract total")
        removed = {id(row) for row in removable[:excess]}
        metrics = [row for row in metrics if id(row) not in removed]
    return comments, metrics

UNIFIED_FIELDS = {
    "source_platform.csv": ("platform_code", "platform_name", "platform_nature_code", "enabled", "created_at", "updated_at"),
    "source_account.csv": ("publisher_id", "source_account_id", "platform_code", "display_name", "publisher_type_code", "verified", "follower_count", "profile_url", "following_count", "total_post_count", "account_created_at", "region", "profile_description", "influence_level", "is_simulated", "data_version", "created_at", "updated_at"),
    "raw_public_opinion.csv": ("content_id", "platform_code", "publisher_id", "source_content_id", "source_url", "title", "content_text", "content_type_code", "published_at", "collected_at", "region", "language", "raw_payload", "is_simulated", "data_version", "created_at", "updated_at"),
    "public_opinion_comment.csv": ("comment_id", "platform_code", "content_id", "publisher_id", "parent_comment_id", "root_comment_id", "source_comment_id", "comment_text", "published_at", "like_count", "reply_count", "sentiment_code", "comment_role", "is_simulated", "data_version", "created_at", "updated_at"),
    "metric_snapshot.csv": ("snapshot_id", "content_id", "snapshot_at", "like_count", "favorite_count", "comment_count", "repost_count", "share_count", "view_count", "hot_rank", "hot_score", "correction_flag", "correction_reason", "is_simulated", "data_version", "created_at"),
    "public_opinion_event.csv": ("event_code", "event_title", "event_summary", "business_topic_code", "primary_business_category_code", "issue_code", "event_type", "current_risk_level", "potential_risk_level", "trend_direction", "escalation_probability", "primary_department", "assist_departments", "event_start_at", "event_end_at", "cross_platform", "media_involved", "regulator_involved", "official_response_involved", "reopened", "is_simulated", "data_version", "created_at", "updated_at"),
    "event_content_relation.csv": ("relation_id", "event_code", "content_id", "relation_type_code", "source_publisher_type_code", "propagation_stage", "is_primary", "is_simulated", "data_version", "created_at"),
    "content_propagation_relation.csv": ("relation_id", "source_content_id", "target_content_id", "relation_type_code", "event_code", "is_simulated", "data_version", "created_at"),
    "simulation_ground_truth.csv": ("id", "content_id", "is_relevant", "sentiment_code", "stance_code", "content_type_code", "primary_business_category_code", "risk_type_codes", "need_handling", "current_risk_level", "potential_risk_level", "should_cluster", "ground_truth_event_code", "unclustered_reason_code", "propagation_curve_code", "label_reason", "label_version", "is_simulated", "data_version", "created_at", "updated_at"),
}
GENERATED_FILES = (*UNIFIED_FIELDS.keys(), "manifest.properties")
PHONE_PATTERN = re.compile(r"(?<!\d)1[3-9]\d{9}(?!\d)")
IDENTITY_PATTERN = re.compile(r"(?<![0-9A-Za-z])\d{17}[0-9Xx](?![0-9A-Za-z])")
CARD_PATTERN = re.compile(r"(?<!\d)\d{13,19}(?!\d)")
DISPLAY_MARKERS = ("模拟", "样本", "测试", "合成", "虚构", "评测", "不对应任何真实", "不对应真实")
VISIBLE_META_PATTERNS = (
    re.compile(r"(?:记录|评论|受理)(?:编号)?[ ：:：-]*[A-Za-z]*-?\d{2,}"),
    re.compile(r"\b(?:CASE|COMMENT)-\d+\b", re.IGNORECASE),
)
DISPLAY_TEXT_FIELDS = {
    "source_account.csv": ("display_name", "profile_url", "profile_description"),
    "raw_public_opinion.csv": ("title", "content_text", "source_url", "raw_payload"),
    "public_opinion_comment.csv": ("comment_text",),
    "public_opinion_event.csv": ("event_title", "event_summary"),
    "simulation_ground_truth.csv": ("label_reason",),
}


def _validate_foundation_vocabularies() -> None:
    """Fail fast if a legacy content rule drifts from the shared Stage C vocabulary."""
    if tuple(platform[1] for platform in PLATFORMS) != FOUNDATION_PLATFORM_CODES:
        raise ValueError("Legacy platform profiles drifted from the Stage C platform dictionary")
    if tuple(PUBLISHER_TYPE_CODES.values()) != FOUNDATION_PUBLISHER_TYPE_CODES:
        raise ValueError("Publisher type mapping drifted from the Stage C vocabulary")
    if tuple(TOPICS) != FOUNDATION_BUSINESS_TOPIC_CODES:
        raise ValueError("Business topic mapping drifted from the Stage C vocabulary")
    if tuple(RISK_CODES.values()) != FOUNDATION_RISK_LEVEL_CODES:
        raise ValueError("Risk level mapping drifted from the Stage C vocabulary")
    if "NEW" not in EVENT_STATUS_CODES:
        raise ValueError("The mock import event status must exist in the Stage C vocabulary")


def _with_version(row: dict, config: MockDataConfig) -> dict:
    # Keep physical CSV rows CRLF-delimited; V3 text fields use spaces rather
    # than embedded line breaks so simple downstream validators remain strict.
    sanitised = {
        key: value.replace("\r\n", " ").replace("\n", " ").replace("\r", " ") if isinstance(value, str) else value
        for key, value in row.items()
    }
    return sanitised | {"is_simulated": "1", "data_version": config.batch_id}


def _presentation_text(value: str) -> str:
    """Reject banned wording at the template boundary instead of masking it on export."""
    normalised = re.sub(r"\s{2,}", " ", value).strip()
    if any(marker in normalised for marker in DISPLAY_MARKERS) or any(pattern.search(normalised) for pattern in VISIBLE_META_PATTERNS):
        raise ValueError("Business-visible template contains a prohibited marker")
    return normalised


def _normalise_rows(config: MockDataConfig, accounts: list[dict], opinions: list[dict], comments: list[dict], metrics: list[dict], events: list[dict], relations: list[dict], truths: list[dict]) -> dict[str, list[dict]]:
    platform_rows = [{key: value for key, value in row.items() if key != "id"} for row in generate_platform_rows(config)]
    platform_codes = {platform[0]: platform[1] for platform in PLATFORMS}
    allocator = DeterministicSnowflakeAllocator(config.baseline_datetime())
    account_ids = {row["publisher_id"]: allocator.code("PUB", platform_codes[row["platform_id"]]) for row in accounts}
    content_ids = {row["opinion_id"]: allocator.code("OPN", platform_codes[row["platform_id"]]) for row in opinions}
    opinion_platforms = {row["opinion_id"]: row["platform_id"] for row in opinions}
    comment_ids = {row["comment_id"]: allocator.code("CMT", platform_codes[opinion_platforms[row["opinion_id"]]]) for row in comments}
    snapshot_ids = {row["snapshot_id"]: allocator.code("MET", platform_codes[opinion_platforms[row["opinion_id"]]]) for row in metrics}
    event_codes = {row["event_cluster_id"]: allocator.code("EVT") for row in events}
    event_relation_ids = {row["relation_id"]: allocator.code("ECR") for row in relations}
    account_rows = []
    for row in accounts:
        account_rows.append(_with_version({
            "publisher_id": account_ids[row["publisher_id"]],
            "source_account_id": f"{platform_codes[row['platform_id']]}-ACCOUNT-{row['publisher_id']}",
            "platform_code": platform_codes[row["platform_id"]],
            "display_name": row["publisher_name"], "publisher_type_code": PUBLISHER_TYPE_CODES[row["publisher_nature"]],
            "verified": str(row["verified"]), "follower_count": str(row["follower_count"]),
            "profile_url": f"https://content.example/{config.batch_id}/publisher/{row['publisher_id']}",
            "following_count": str(row["following_count"]), "total_post_count": str(row["total_post_count"]),
            "account_created_at": row["account_created_at"], "region": row["region"],
            "profile_description": _presentation_text(row["profile_description"]), "influence_level": row["influence_level"],
            "created_at": row["created_at"], "updated_at": row["updated_at"],
        }, config))
    opinion_rows = []
    for row in opinions:
        opinion_rows.append(_with_version({
            "content_id": content_ids[row["opinion_id"]], "platform_code": platform_codes[row["platform_id"]], "publisher_id": account_ids[row["publisher_id"]],
            "source_content_id": row["source_content_id"], "source_url": row["source_url"], "title": _presentation_text(row["title"]),
            "content_text": _presentation_text(row["content"]), "content_type_code": CONTENT_TYPE_CODES[row["content_type"]],
            "published_at": row["publish_time"],
            "collected_at": row["crawl_time"], "region": row["region"], "language": row["language"],
            "raw_payload": _presentation_text(row["raw_payload"]), "created_at": row["created_at"], "updated_at": row["updated_at"],
        }, config))
    comment_rows = []
    for row in comments:
        comment_rows.append(_with_version({
            "comment_id": comment_ids[row["comment_id"]], "platform_code": platform_codes[opinion_platforms[row["opinion_id"]]],
            "content_id": content_ids[row["opinion_id"]], "publisher_id": account_ids[row["publisher_id"]],
            "parent_comment_id": comment_ids[row["parent_comment_id"]] if row["parent_comment_id"] else "",
            "root_comment_id": comment_ids[row["parent_comment_id"]] if row["parent_comment_id"] else "",
            "source_comment_id": row["source_comment_id"],
            "comment_text": _presentation_text(row["content"]), "published_at": row["publish_time"], "like_count": str(row["like_count"]),
            "reply_count": str(row["reply_count"]), "sentiment_code": row["sentiment"], "comment_role": row["comment_role"],
            "created_at": row["created_at"], "updated_at": row["updated_at"],
        }, config))
    metric_rows = []
    for row in metrics:
        metric_rows.append(_with_version({
            "snapshot_id": snapshot_ids[row["snapshot_id"]], "content_id": content_ids[row["opinion_id"]], "snapshot_at": row["collect_time"],
            "like_count": str(row["like_count"]), "favorite_count": str(row["collect_count"]),
            "comment_count": str(row["comment_count"]), "repost_count": str(row["repost_count"]), "share_count": str(row["share_count"]),
            "view_count": str(row["view_count"]), "hot_rank": row["hot_rank"], "hot_score": row["hot_score"],
            "correction_flag": "0", "correction_reason": "",
            "created_at": row["created_at"],
        }, config))
    event_rows = []
    for row in events:
        event_rows.append(_with_version({
            "event_code": event_codes[row["event_cluster_id"]], "event_title": _presentation_text(row["event_title"]), "event_summary": _presentation_text(row["event_summary"]),
            "business_topic_code": row["business_topic"], "primary_business_category_code": TOPIC_CATEGORY[row["business_topic"]], "issue_code": row["issue_code"], "event_type": row["event_type"],
            "current_risk_level": RISK_CODES[row["current_risk_level"]], "potential_risk_level": RISK_CODES[row["potential_risk_level"]],
            "trend_direction": row["trend_direction"], "escalation_probability": row["escalation_probability"],
            "primary_department": row["primary_department"], "assist_departments": row["assist_departments"],
            "event_start_at": row["event_start_time"], "event_end_at": row["event_end_time"],
            "cross_platform": str(row["cross_platform"]), "media_involved": str(row["media_involved"]),
            "regulator_involved": str(row["regulator_involved"]), "official_response_involved": str(row["official_response_involved"]),
            "reopened": str(row["reopened"]), "created_at": row["created_at"], "updated_at": row["updated_at"],
        }, config))
    relation_rows = []
    for row in relations:
        relation_rows.append(_with_version({
            "relation_id": event_relation_ids[row["relation_id"]], "event_code": event_codes[row["event_cluster_id"]], "content_id": content_ids[row["opinion_id"]],
            "relation_type_code": RELATION_TYPE_CODES[row["relation_type"]],
            "source_publisher_type_code": PUBLISHER_TYPE_CODES[row["source_role"]], "propagation_stage": row["propagation_stage"],
            "is_primary": str(row["is_core_content"]), "created_at": row["created_at"],
        }, config))
    relations_by_event = defaultdict(list)
    for row in relations:
        relations_by_event[row["event_cluster_id"]].append(row)
    propagation_rows = []
    relation_id = 1
    for event_code, event_relations in relations_by_event.items():
        source = event_relations[0]["opinion_id"]
        for relation in event_relations[1:]:
            propagation_rows.append(_with_version({
                "relation_id": allocator.code("CPR"), "source_content_id": content_ids[source],
                "target_content_id": content_ids[relation["opinion_id"]], "relation_type_code": RELATION_TYPE_CODES[relation["relation_type"]],
                "event_code": event_codes[event_code], "created_at": relation["created_at"],
            }, config))
            relation_id += 1
    truth_rows = []
    for row in truths:
        truth_rows.append(_with_version({
            "id": allocator.code("GTL"), "content_id": content_ids[row["opinion_id"]], "is_relevant": str(row["is_relevant"]),
            "sentiment_code": SENTIMENT_CODES[row["sentiment"]], "stance_code": STANCE_CODES[row["stance"]], "content_type_code": CONTENT_TYPE_CODES[row["content_type"]],
            "primary_business_category_code": row["primary_business_category_code"], "risk_type_codes": row["risk_type"],
            "need_handling": str(row["need_handling"]), "current_risk_level": RISK_CODES[row["current_risk_level"]], "potential_risk_level": RISK_CODES[row["potential_risk_level"]],
            "should_cluster": str(row["should_cluster"]), "ground_truth_event_code": event_codes[row["event_cluster_id"]] if row["event_cluster_id"] else "", "unclustered_reason_code": row["unclustered_reason_code"],
            "propagation_curve_code": row["propagation_curve_code"], "label_reason": _presentation_text(row["label_reason"]), "label_version": row["label_version"],
            "created_at": row["created_at"], "updated_at": row["updated_at"],
        }, config))
    return {
        "source_platform.csv": platform_rows, "source_account.csv": account_rows,
        "raw_public_opinion.csv": opinion_rows, "public_opinion_comment.csv": comment_rows,
        "metric_snapshot.csv": metric_rows, "public_opinion_event.csv": event_rows,
        "event_content_relation.csv": relation_rows, "content_propagation_relation.csv": propagation_rows,
        "simulation_ground_truth.csv": truth_rows,
    }


def _read_csv(path: Path) -> list[dict[str, str]]:
    with path.open(encoding="utf-8", newline="") as source:
        return list(csv.DictReader(source))


def _unique(rows: list[dict[str, str]], fields: tuple[str, ...], label: str) -> None:
    values = [tuple(row[field] for field in fields) for row in rows]
    if len(values) != len(set(values)):
        raise ValueError(f"Duplicate {label} key")


def _assert_safe(rows_by_file: dict[str, list[dict[str, str]]]) -> None:
    forbidden_banks = ("中国银行", "工商银行", "建设银行", "农业银行", "招商银行", "交通银行", "浦发银行", "中信银行", "民生银行", "兴业银行", "平安银行")
    for filename, rows in rows_by_file.items():
        for row in rows:
            for field, value in row.items():
                if PHONE_PATTERN.search(value) or IDENTITY_PATTERN.search(value) or CARD_PATTERN.search(value):
                    raise ValueError(f"Potential sensitive numeric data in {filename}.{field}")
                if any(bank in value for bank in forbidden_banks):
                    raise ValueError(f"Real bank name in {filename}.{field}")
        for field in DISPLAY_TEXT_FIELDS.get(filename, ()):
            if any(marker in row[field] for marker in DISPLAY_MARKERS) or any(pattern.search(row[field]) for pattern in VISIBLE_META_PATTERNS):
                raise ValueError(f"Synthetic marker in display field {filename}.{field}")


def _write_manifest(config: MockDataConfig, rows_by_file: dict[str, list[dict]], output: Path) -> None:
    lines = [
        f"batch_id={config.batch_id}", f"data_version={config.batch_id}", "dataset_type=SIMULATED_PUBLIC_OPINION",
        "csv_line_ending=CRLF", f"generator_version={config.generator_version}",
        f"global_seed={config.global_seed}", f"baseline_time={config.baseline_time}", "output_encoding=UTF-8",
        "output_schema=unified-mock-v2", "id_scheme=SNOWFLAKE_41_10_12", f"id_epoch={SNOWFLAKE_EPOCH.isoformat()}",
        f"id_worker_id={MOCK_WORKER_ID}", "id_public_encoding=CROCKFORD_BASE32",
        f"config_sha256={hashlib.sha256(config.canonical_json().encode('utf-8')).hexdigest()}",
    ]
    for filename in sorted(rows_by_file):
        lines.append(f"{filename}.record_count={len(rows_by_file[filename])}")
        lines.append(f"{filename}.sha256={sha256(output / filename)}")
    truths = rows_by_file["simulation_ground_truth.csv"]
    reason_counts = Counter(row["unclustered_reason_code"] for row in truths if row["unclustered_reason_code"])
    snapshots = Counter(row["content_id"] for row in rows_by_file["metric_snapshot.csv"])
    curve_counts = Counter(row["propagation_curve_code"] for row in truths)
    lines.extend([
        f"event_count={len(rows_by_file['public_opinion_event.csv'])}",
        f"event_relation_count={len(rows_by_file['event_content_relation.csv'])}",
        f"clustered_content_count={sum(row['should_cluster'] == '1' for row in truths)}",
        f"unclustered_content_count={sum(row['should_cluster'] == '0' for row in truths)}",
        f"unclustered_irrelevant_count={reason_counts['IRRELEVANT']}",
        f"unclustered_positive_single_count={reason_counts['POSITIVE_SINGLE']}",
        f"unclustered_low_risk_single_count={reason_counts['LOW_RISK_SINGLE']}",
        f"unclustered_no_similar_content_count={reason_counts['NO_SIMILAR_CONTENT']}",
        f"snapshot_total_count={len(rows_by_file['metric_snapshot.csv'])}",
        f"snapshot_count_3={sum(count == 3 for count in snapshots.values())}",
        f"snapshot_count_4={sum(count == 4 for count in snapshots.values())}",
        f"snapshot_count_5={sum(count == 5 for count in snapshots.values())}",
        f"snapshot_count_6={sum(count == 6 for count in snapshots.values())}",
        f"stable_curve_count={curve_counts['STABLE']}",
        f"slow_growth_curve_count={curve_counts['SLOW_GROWTH']}",
        f"rapid_growth_curve_count={curve_counts['RAPID_GROWTH']}",
        f"secondary_outbreak_curve_count={curve_counts['SECONDARY_OUTBREAK']}",
    ])
    with (output / "manifest.properties").open("w", encoding="utf-8", newline="\n") as manifest:
        manifest.write("\n".join(lines) + "\n")


def validate_dataset(config: MockDataConfig, output: Path) -> None:
    rows_by_file = {filename: _read_csv(output / filename) for filename in UNIFIED_FIELDS}
    for filename in UNIFIED_FIELDS:
        data = (output / filename).read_bytes()
        if data.startswith(b"\xef\xbb\xbf"):
            raise ValueError(f"UTF-8 BOM is not permitted: {filename}")
        if b"\n" in data.replace(b"\r\n", b"") or not data.endswith(b"\r\n"):
            raise ValueError(f"CSV line ending must be CRLF: {filename}")
    for filename, rows in rows_by_file.items():
        if tuple(rows[0]) != UNIFIED_FIELDS[filename]:
            raise ValueError(f"Unexpected field order in {filename}")
        if filename != "source_platform.csv":
            if any(row["is_simulated"] != "1" or row["data_version"] != config.batch_id for row in rows):
                raise ValueError(f"Invalid simulation markers in {filename}")
    platforms, accounts = rows_by_file["source_platform.csv"], rows_by_file["source_account.csv"]
    opinions, comments = rows_by_file["raw_public_opinion.csv"], rows_by_file["public_opinion_comment.csv"]
    metrics, events = rows_by_file["metric_snapshot.csv"], rows_by_file["public_opinion_event.csv"]
    relations, propagations = rows_by_file["event_content_relation.csv"], rows_by_file["content_propagation_relation.csv"]
    truths = rows_by_file["simulation_ground_truth.csv"]
    _unique(platforms, ("platform_code",), "platform code")
    _unique(accounts, ("publisher_id",), "publisher id"); _unique(accounts, ("data_version", "platform_code", "source_account_id"), "source account business")
    _unique(opinions, ("content_id",), "content id"); _unique(opinions, ("data_version", "platform_code", "source_content_id"), "content business")
    _unique(comments, ("comment_id",), "comment id"); _unique(comments, ("data_version", "platform_code", "source_comment_id"), "comment business")
    _unique(metrics, ("content_id", "snapshot_at"), "metric snapshot")
    _unique(events, ("event_code",), "event code"); _unique(relations, ("event_code", "content_id", "relation_type_code"), "event relation"); _unique(relations, ("content_id",), "content event relation")
    _unique(truths, ("content_id",), "ground-truth content")
    public_identifiers = [row["publisher_id"] for row in accounts]
    public_identifiers += [row["content_id"] for row in opinions]
    public_identifiers += [row["comment_id"] for row in comments]
    public_identifiers += [row["snapshot_id"] for row in metrics]
    public_identifiers += [row["event_code"] for row in events]
    public_identifiers += [row["relation_id"] for row in relations + propagations]
    public_identifiers += [row["id"] for row in truths]
    if len(public_identifiers) != len(set(public_identifiers)):
        raise ValueError("Public Snowflake identifiers must be globally unique")
    public_id_pattern = re.compile(r"^(?:PUB-[A-Z0-9_]+|OPN-[A-Z0-9_]+|CMT-[A-Z0-9_]+|MET-[A-Z0-9_]+|EVT|ECR|CPR|GTL)-[0-9A-HJKMNP-TV-Z]{13}$")
    if any(not public_id_pattern.fullmatch(value) for value in public_identifiers):
        raise ValueError("Invalid public Snowflake identifier format")
    platform_codes = {row["platform_code"] for row in platforms}
    account_by_key = {(row["platform_code"], row["publisher_id"]): row for row in accounts}
    content_by_id = {row["content_id"]: row for row in opinions}
    if any(row["platform_code"] not in platform_codes for row in accounts + opinions + comments):
        raise ValueError("Unknown platform reference")
    if any((row["platform_code"], row["publisher_id"]) not in account_by_key for row in opinions):
        raise ValueError("Unknown content publisher")
    comments_by_id = {row["comment_id"]: row for row in comments}
    for row in comments:
        parent = row["parent_comment_id"]
        root = row["root_comment_id"]
        if row["content_id"] not in content_by_id or (row["platform_code"], row["publisher_id"]) not in account_by_key:
            raise ValueError("Unknown comment reference")
        if bool(parent) != bool(root):
            raise ValueError("Comment parent/root must be populated together")
        if parent and (parent not in comments_by_id or root not in comments_by_id):
            raise ValueError("Unknown comment parent or root")
        if parent and (comments_by_id[parent]["content_id"] != row["content_id"] or comments_by_id[root]["content_id"] != row["content_id"]):
            raise ValueError("Comment hierarchy crosses content")
    for comment in comments:
        seen, current = set(), comment
        while current["parent_comment_id"]:
            if current["comment_id"] in seen:
                raise ValueError("Comment hierarchy cycle")
            seen.add(current["comment_id"])
            current = comments_by_id[current["parent_comment_id"]]
    if any(row["content_id"] not in content_by_id for row in metrics + relations + truths):
        raise ValueError("Unknown content reference")
    event_codes = {row["event_code"] for row in events}
    if any(row["event_code"] not in event_codes for row in relations):
        raise ValueError("Unknown event relation")
    if any(row["ground_truth_event_code"] and row["ground_truth_event_code"] not in event_codes for row in truths):
        raise ValueError("Unknown ground-truth event")
    if any(row["source_content_id"] not in content_by_id or row["target_content_id"] not in content_by_id for row in propagations):
        raise ValueError("Unknown propagation content")
    snapshots_by_content: dict[str, list[str]] = defaultdict(list)
    metrics_by_content: dict[str, list[dict[str, str]]] = defaultdict(list)
    for row in metrics:
        if any(int(row[field]) < 0 for field in ("like_count", "favorite_count", "comment_count", "repost_count", "share_count", "view_count")):
            raise ValueError("Negative metric")
        snapshots_by_content[row["content_id"]].append(row["snapshot_at"])
        metrics_by_content[row["content_id"]].append(row)
    if set(content_by_id) != {row["content_id"] for row in truths}:
        raise ValueError("Every content must have exactly one ground-truth row")
    if all(row["share_count"] == row["repost_count"] for row in metrics):
        raise ValueError("share_count and repost_count must not be a copied field")
    for content_id, values in snapshots_by_content.items():
        if len(values) < 3 or values != sorted(values) or len(values) != len(set(values)):
            raise ValueError("Metric snapshots must be unique, increasing, and at least three")
        if any(datetime.strptime(value, "%Y-%m-%d %H:%M:%S") < datetime.strptime(content_by_id[content_id]["published_at"], "%Y-%m-%d %H:%M:%S") for value in values):
            raise ValueError("Metric snapshot precedes publication")
        for field in ("like_count", "favorite_count", "comment_count", "repost_count", "share_count", "view_count"):
            sequence = [int(row[field]) for row in metrics_by_content[content_id]]
            if sequence != sorted(sequence):
                raise ValueError(f"Metric {field} decreases without a correction")
        if any(row["correction_flag"] != "0" or row["correction_reason"] for row in metrics_by_content[content_id]):
            raise ValueError("V3 must not generate metric correction scenarios")
    relation_by_content = {row["content_id"]: row["event_code"] for row in relations}
    for truth in truths:
        if truth["is_relevant"] not in {"0", "1"} or truth["should_cluster"] not in {"0", "1"}:
            raise ValueError("Ground-truth boolean field is invalid")
        clustered = truth["should_cluster"] == "1"
        if clustered != (truth["content_id"] in relation_by_content):
            raise ValueError("Ground-truth cluster flag and event relation disagree")
        if clustered and truth["ground_truth_event_code"] != relation_by_content[truth["content_id"]]:
            raise ValueError("Ground-truth event and event relation disagree")
        if not clustered and (truth["ground_truth_event_code"] or not truth["unclustered_reason_code"]):
            raise ValueError("Unclustered content requires only an unclustered reason")
        if not clustered and truth["unclustered_reason_code"] not in {"IRRELEVANT", "POSITIVE_SINGLE", "LOW_RISK_SINGLE", "NO_SIMILAR_CONTENT"}:
            raise ValueError("Unknown unclustered reason")
        if truth["primary_business_category_code"] and truth["primary_business_category_code"] not in BUSINESS_CATEGORIES:
            raise ValueError("Unknown frozen business category")
        if truth["is_relevant"] == "0" and (truth["need_handling"] != "0" or truth["current_risk_level"] != "LOW" or truth["potential_risk_level"] != "LOW"):
            raise ValueError("Irrelevant content cannot be labelled a business risk")
        priority = truth["current_risk_level"] in {"HIGH", "CRITICAL"} or truth["potential_risk_level"] in {"HIGH", "CRITICAL"} or clustered
        if priority and not 4 <= len(snapshots_by_content[truth["content_id"]]) <= 6:
            raise ValueError("Priority-risk content requires four to six snapshots")
    if any(sum(1 for row in relations if row["event_code"] == event_code) < 2 for event_code in event_codes):
        raise ValueError("Every event must contain at least two contents")
    _assert_safe(rows_by_file)
    manifest = dict(line.split("=", 1) for line in (output / "manifest.properties").read_text(encoding="utf-8").splitlines())
    for filename, rows in rows_by_file.items():
        if manifest.get(f"{filename}.record_count") != str(len(rows)) or manifest.get(f"{filename}.sha256") != sha256(output / filename):
            raise ValueError(f"Manifest mismatch for {filename}")
    expected_stats = {
        "event_count": len(events), "event_relation_count": len(relations),
        "clustered_content_count": sum(row["should_cluster"] == "1" for row in truths),
        "unclustered_content_count": sum(row["should_cluster"] == "0" for row in truths),
        "snapshot_total_count": len(metrics),
    }
    reasons = Counter(row["unclustered_reason_code"] for row in truths)
    expected_stats.update({
        "unclustered_irrelevant_count": reasons["IRRELEVANT"], "unclustered_positive_single_count": reasons["POSITIVE_SINGLE"],
        "unclustered_low_risk_single_count": reasons["LOW_RISK_SINGLE"], "unclustered_no_similar_content_count": reasons["NO_SIMILAR_CONTENT"],
    })
    counts = Counter(len(values) for values in snapshots_by_content.values())
    expected_stats.update({f"snapshot_count_{count}": counts[count] for count in (3, 4, 5, 6)})
    curves = Counter(row["propagation_curve_code"] for row in truths)
    expected_stats.update({
        "stable_curve_count": curves["STABLE"], "slow_growth_curve_count": curves["SLOW_GROWTH"],
        "rapid_growth_curve_count": curves["RAPID_GROWTH"], "secondary_outbreak_curve_count": curves["SECONDARY_OUTBREAK"],
    })
    if any(manifest.get(key) != str(value) for key, value in expected_stats.items()):
        raise ValueError("Manifest statistics mismatch")
    if (output / "public_opinion_media.csv").exists():
        raise ValueError("V3 must not generate a media attachment CSV")


def generate(config: MockDataConfig, output: Path, *, replace: bool = False) -> dict[str, str]:
    if config.publisher_accounts_per_platform != 18 or config.publisher_count_overrides:
        raise ValueError("The unified full dataset preserves the legacy 18 accounts per platform distribution")
    _validate_foundation_vocabularies()
    global BATCH, SEED, BASE, START
    BATCH, SEED, BASE = config.batch_id, config.global_seed, config.baseline_datetime()
    START = BASE - timedelta(days=29, hours=12)
    output.mkdir(parents=True, exist_ok=True)
    existing = [filename for filename in GENERATED_FILES if (output / filename).exists()]
    if existing and not replace:
        raise FileExistsError(f"Refusing to overwrite generated files: {', '.join(existing)}")
    for filename in existing:
        (output / filename).unlink()
    accounts = publishers()
    events = build_events()
    opinions, truths, relations = rows_for_opinions(random.Random(derive_seed(SEED, "content_generation", BATCH)), accounts, events)
    comments, metrics = comments_and_metrics(random.Random(derive_seed(SEED, "comment_and_metric_generation", BATCH)), opinions, accounts, truths)
    rows_by_file = _normalise_rows(config, accounts, opinions, comments, metrics, events, relations, truths)
    for filename, rows in rows_by_file.items():
        write_rfc4180_csv(output / filename, UNIFIED_FIELDS[filename], rows)
    _write_manifest(config, rows_by_file, output)
    validate_dataset(config, output)
    return {filename: sha256(output / filename) for filename in GENERATED_FILES}


def validate_repeatability(config: MockDataConfig) -> None:
    from tempfile import TemporaryDirectory

    with TemporaryDirectory() as first, TemporaryDirectory() as second:
        if generate(config, Path(first)) != generate(config, Path(second)):
            raise ValueError("Repeated generation did not produce byte-identical files")


def main() -> None:
    parser = argparse.ArgumentParser(description="Generate the unified deterministic mock dataset.")
    parser.add_argument("--config", type=Path, help="Stage C properties configuration file")
    parser.add_argument("--output-dir", type=Path, default=DEFAULT_OUTPUT)
    parser.add_argument("--replace", action="store_true", help="Replace only known generated files in the output directory")
    parser.add_argument("--verify-repeatability", action="store_true")
    args = parser.parse_args()
    config = MockDataConfig() if args.config is None else load_config(args.config)
    hashes = generate(config, args.output_dir, replace=args.replace)
    if args.verify_repeatability:
        validate_repeatability(config)
    print(json.dumps(hashes, ensure_ascii=False, sort_keys=True))


if __name__ == "__main__":
    main()
