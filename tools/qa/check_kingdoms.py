"""Validate saved daily measurements, independent of the game or the original test worlds."""
import csv
from itertools import groupby
from pathlib import Path


def verify(path):
    with path.open(encoding="utf-8", newline="") as stream:
        cases = set()
        for case, group in groupby(csv.DictReader(stream, delimiter="\t"), lambda row: row["case"]):
            assert case not in cases, case
            cases.add(case)
            deaths = damage = served = demand = visits = missing = 0
            for day, record in enumerate(group, 1):
                row = {key: int(value) for key, value in record.items()
                       if key not in ("case", "town", "version")}
                assert row["day"] == day and min(row.values()) >= 0, (case, day)
                assert deaths <= row["deaths"] and damage <= row["damage_events"], (case, day)
                assert row["active_guards"] <= row["guards"] <= 6, (case, day)
                assert row["portions"] <= row["need"] <= 2, (case, day)
                assert row["harvest"] <= 4 and row["stored_grain"] <= 90, (case, day)
                assert row["visits"] <= 4 and row["unrest"] <= 100, (case, day)
                assert row["treasury"] >= 60, (case, day)
                served += row["portions"]
                demand += row["need"]
                visits += row["visits"]
                missing += int(row["portions"] < row["need"])
                deaths, damage = row["deaths"], row["damage_events"]
                if day == 16:
                    print(case, "16d", deaths, f"meals={served}/{demand}", "shortages", missing,
                          "visits", visits, "treasury", row["treasury"])
            assert day >= 16, case
        assert cases


if __name__ == "__main__":
    if not __debug__:
        raise RuntimeError("Run without -O to enable checks")
    verify(Path(__file__).resolve().parents[2] / "docs" / "kingdoms-survival.tsv")
