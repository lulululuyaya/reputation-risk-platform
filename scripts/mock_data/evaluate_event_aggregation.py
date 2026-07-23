#!/usr/bin/env python3
"""Offline event aggregation evaluation for SUNFLOWER mock data.

This script reads only CSV files and never writes production event tables. Ground Truth is
used exclusively as an offline label source.
"""

from __future__ import annotations

import csv
import itertools
import json
from collections import Counter
from pathlib import Path


def load(base: Path):
    truth: dict[str, str | None] = {}
    issues: dict[str, str] = {}
    titles: dict[str, str] = {}
    with (base / "simulation_ground_truth.csv").open(newline="", encoding="utf-8") as handle:
        for row in csv.DictReader(handle):
            content_id = row["content_id"]
            issues[content_id] = row["primary_business_category_code"] or "UNCLASSIFIED"
            truth[content_id] = row["ground_truth_event_code"] if row["should_cluster"] == "1" and row["ground_truth_event_code"] else None
    predicted: dict[str, str] = {}
    with (base / "event_content_relation.csv").open(newline="", encoding="utf-8") as handle:
        for row in csv.DictReader(handle):
            predicted[row["content_id"]] = row["event_code"]
    with (base / "raw_public_opinion.csv").open(newline="", encoding="utf-8") as handle:
        for row in csv.DictReader(handle):
            titles[row["content_id"]] = row["title"]
    return predicted, truth, issues, titles


def evaluate(predicted: dict[str, str | None], truth: dict[str, str | None], issues: dict[str, str], titles: dict[str, str]):
    contents = sorted(set(predicted) | set(truth))
    predicted_pairs = truth_pairs = true_positive = false_merge = missed_merge = 0
    false_merge_examples = []
    missed_merge_examples = []
    for left, right in itertools.combinations(contents, 2):
        predicted_same = predicted.get(left) is not None and predicted.get(left) == predicted.get(right)
        truth_same = truth.get(left) is not None and truth.get(left) == truth.get(right)
        predicted_pairs += int(predicted_same)
        truth_pairs += int(truth_same)
        true_positive += int(predicted_same and truth_same)
        false_merge += int(predicted_same and not truth_same)
        missed_merge += int((not predicted_same) and truth_same)
        if predicted_same and not truth_same and len(false_merge_examples) < 5:
            false_merge_examples.append(example(left, right, predicted.get(left), truth.get(left), truth.get(right), titles))
        if (not predicted_same) and truth_same and len(missed_merge_examples) < 5:
            missed_merge_examples.append(example(left, right, truth.get(left), predicted.get(left), predicted.get(right), titles))

    precision = true_positive / predicted_pairs if predicted_pairs else 0
    recall = true_positive / truth_pairs if truth_pairs else 0
    f1 = 2 * precision * recall / (precision + recall) if precision + recall else 0
    sizes = Counter(Counter(predicted.values()).values())
    by_issue = {}
    for issue in sorted(set(issues.values())):
        ids = [content for content in contents if issues.get(content) == issue]
        by_issue[issue] = issue_metrics(ids, predicted, truth)
    return {
        "contentCount": len(contents),
        "predictedClusteredContent": len(predicted),
        "truthClusteredContent": sum(value is not None for value in truth.values()),
        "predictedEventCount": len(set(predicted.values())),
        "truthEventCount": len({value for value in truth.values() if value}),
        "pairwisePrecision": round(precision, 6),
        "pairwiseRecall": round(recall, 6),
        "pairwiseF1": round(f1, 6),
        "falseMergeCount": false_merge,
        "missedMergeCount": missed_merge,
        "singletonEventRatio": round(sizes.get(1, 0) / sum(sizes.values()), 6) if sizes else 0,
        "eventSizeDistribution": dict(sorted(sizes.items())),
        "falseMergeExamples": false_merge_examples,
        "missedMergeExamples": missed_merge_examples,
        "byIssue": by_issue,
    }


def issue_metrics(ids, predicted, truth):
    predicted_pairs = truth_pairs = true_positive = false_merge = missed_merge = 0
    for left, right in itertools.combinations(ids, 2):
        predicted_same = predicted.get(left) is not None and predicted.get(left) == predicted.get(right)
        truth_same = truth.get(left) is not None and truth.get(left) == truth.get(right)
        predicted_pairs += int(predicted_same)
        truth_pairs += int(truth_same)
        true_positive += int(predicted_same and truth_same)
        false_merge += int(predicted_same and not truth_same)
        missed_merge += int((not predicted_same) and truth_same)
    precision = true_positive / predicted_pairs if predicted_pairs else 0
    recall = true_positive / truth_pairs if truth_pairs else 0
    f1 = 2 * precision * recall / (precision + recall) if precision + recall else 0
    return {
        "precision": round(precision, 6),
        "recall": round(recall, 6),
        "f1": round(f1, 6),
        "falseMerge": false_merge,
        "missedMerge": missed_merge,
    }


def example(left, right, event, left_truth, right_truth, titles):
    return {
        "left": left,
        "right": right,
        "event": event,
        "leftLabel": left_truth,
        "rightLabel": right_truth,
        "leftTitle": titles.get(left),
        "rightTitle": titles.get(right),
    }


if __name__ == "__main__":
    base = Path("data/mock")
    predicted, truth, issues, titles = load(base)
    print(json.dumps(evaluate(predicted, truth, issues, titles), ensure_ascii=False, indent=2))
