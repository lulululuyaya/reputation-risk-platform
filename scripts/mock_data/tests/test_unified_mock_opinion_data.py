import csv
import sys
import tempfile
import unittest
from pathlib import Path

SCRIPT_DIR = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(SCRIPT_DIR))

from generate_mock_opinion_data import UNIFIED_FIELDS, generate, validate_dataset  # noqa: E402
from stage_c_foundation import MockDataConfig  # noqa: E402


class UnifiedMockOpinionDataTests(unittest.TestCase):
    def test_generates_canonical_full_dataset(self):
        with tempfile.TemporaryDirectory() as directory:
            output = Path(directory)
            config = MockDataConfig()
            hashes = generate(config, output)

            self.assertEqual(set(hashes), {*UNIFIED_FIELDS, "manifest.properties"})
            with (output / "raw_public_opinion.csv").open(encoding="utf-8", newline="") as source:
                contents = list(csv.DictReader(source))
            self.assertEqual(len(contents), 600)
            self.assertTrue(all(row["is_simulated"] == "1" for row in contents))
            self.assertTrue(all(row["data_version"] == config.batch_id for row in contents))
            self.assertTrue(all(row["content_id"].startswith("OPN-") for row in contents))
            self.assertTrue(all(len(row["content_id"].rsplit("-", 1)[1]) == 13 for row in contents))
            validate_dataset(config, output)

            with (output / "simulation_ground_truth.csv").open(encoding="utf-8", newline="") as source:
                truths = list(csv.DictReader(source))
            self.assertEqual(len(truths), 600)
            self.assertTrue(all(row["should_cluster"] in {"0", "1"} for row in truths))
            self.assertTrue(all(not row["ground_truth_event_code"] for row in truths if row["should_cluster"] == "0"))
            forbidden = ("模拟", "样本", "合成", "测试", "虚构", "评测", "不对应任何真实", "不对应真实")
            display_fields = {
                "source_account.csv": ("display_name", "profile_url", "profile_description"),
                "raw_public_opinion.csv": ("title", "content_text", "source_url", "raw_payload"),
                "public_opinion_comment.csv": ("comment_text",),
                "public_opinion_event.csv": ("event_title", "event_summary"),
                "simulation_ground_truth.csv": ("label_reason",),
            }
            for filename, fields in display_fields.items():
                with (output / filename).open(encoding="utf-8", newline="") as source:
                    rows = csv.DictReader(source)
                    for row in rows:
                        for field in fields:
                            value = row[field]
                            for marker in forbidden:
                                self.assertNotIn(marker, value)
                            self.assertNotRegex(value, r"(?:记录|评论|受理)(?:编号)?[ ：:：-]*[A-Za-z]*-?\d{2,}")
                            self.assertNotRegex(value, r"\b(?:CASE|COMMENT)-\d+\b")

    def test_same_config_is_byte_identical_and_batches_are_namespaced(self):
        default = MockDataConfig()
        other_batch = MockDataConfig(batch_id="MOCK_20260721_V1")
        with tempfile.TemporaryDirectory() as first, tempfile.TemporaryDirectory() as second, tempfile.TemporaryDirectory() as third:
            first_hashes = generate(default, Path(first))
            second_hashes = generate(default, Path(second))
            generate(other_batch, Path(third))
            self.assertEqual(first_hashes, second_hashes)
            self.assertNotEqual(
                (Path(first) / "raw_public_opinion.csv").read_bytes(),
                (Path(third) / "raw_public_opinion.csv").read_bytes(),
            )


if __name__ == "__main__":
    unittest.main()
