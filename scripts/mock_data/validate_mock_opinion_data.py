#!/usr/bin/env python3
"""Validate the unified deterministic mock dataset without database access."""

from __future__ import annotations

import argparse
from pathlib import Path

from generate_mock_opinion_data import DEFAULT_OUTPUT, validate_dataset
from stage_c_foundation import MockDataConfig, load_config


def main() -> None:
    parser = argparse.ArgumentParser(description="Validate unified mock CSV files and manifest hashes.")
    parser.add_argument("--config", type=Path, help="Stage C properties configuration file")
    parser.add_argument("--output-dir", type=Path, default=DEFAULT_OUTPUT)
    args = parser.parse_args()
    config = MockDataConfig() if args.config is None else load_config(args.config)
    validate_dataset(config, args.output_dir)
    print("UNIFIED MOCK DATA VALIDATION PASSED")


if __name__ == "__main__":
    main()
