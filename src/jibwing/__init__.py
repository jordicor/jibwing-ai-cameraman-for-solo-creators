"""Jibwing's product entry point; all camera and AI implementation is Opticnerve."""

from pathlib import Path


def main(argv=None) -> int:
    from opticnerve.products import run

    return run(Path(__file__).with_name("profile.json"), argv)
