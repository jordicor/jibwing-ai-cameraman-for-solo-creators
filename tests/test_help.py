import datetime
import unittest
from pathlib import Path

import jibwing

from opticnerve.companion.app_help import HelpLibrary
from opticnerve.products import ProductProfile

JIBWING = Path(jibwing.__file__).parent
PROFILE = JIBWING / "profile.json"
ANDROID_RES = Path(__file__).resolve().parents[1] / "android" / "app" / "src" / "main" / "res"
# The Android resource folders of the languages in app_languages (values is English).
RESOURCE_LANGUAGES = {
    "English": "values",
    "Spanish": "values-es",
    "Japanese": "values-ja",
    "Korean": "values-ko",
    "German": "values-de",
}


class ShippedGuideTests(unittest.TestCase):
    def test_jibwing_ships_a_guide_its_profile_finds_and_every_article_is_valid(self):
        profile = ProductProfile.load(PROFILE)
        self.assertEqual(profile.help, JIBWING / "help")
        library = HelpLibrary.load(profile.help, profile.app_languages)  # Fails on any malformed article or unknown related id.
        self.assertIn("overview", library.articles)
        # Review dates are editorial metadata: validate them here, without making them a server prerequisite.
        for path in sorted(profile.help.glob("*.md")):
            with self.subTest(article=path.name):
                header = path.read_text(encoding="utf-8").split("---", 2)[1]
                dates = [line.partition(":")[2].strip() for line in header.splitlines() if line.startswith("last_reviewed:")]
                self.assertEqual(len(dates), 1)
                datetime.date.fromisoformat(dates[0])

    def test_common_questions_find_their_article_first(self):
        library = HelpLibrary.load(JIBWING / "help", ProductProfile.load(PROFILE).app_languages)
        for query, expected in (
            ("hide the preview", "pocket_view"),
            ("how noisy is it here", "sound_check"),
            ("talk to me through the phone speaker", "audio_routes"),
            ("histogram", "image_analysis"),
            ("follow me", "person_following"),
            ("keep tracking that horse", "object_tracking"),
            ("what can you do", "overview"),
            ("look through my rear camera", "phone_cameras"),
            ("change white balance", "camera_settings"),
            ("keep screen on", "main_screen"),
            ("spoken code", "voice_command_security"),
            ("my 3 o'clock", "framing_and_moves"),
            ("speak another language", "ai_language_and_instructions"),
            ("custom instructions not accepted", "ai_language_and_instructions"),
            ("act like an elf character", "ai_language_and_instructions"),
        ):
            with self.subTest(query=query):
                self.assertEqual(library.search(query)[0].id, expected)

    def test_the_profile_names_exactly_the_languages_the_app_ships(self):
        languages = ProductProfile.load(PROFILE).app_languages
        shipped = {path.name for path in ANDROID_RES.glob("values*") if (path / "strings.xml").is_file()}
        self.assertEqual(shipped, {RESOURCE_LANGUAGES[language] for language in languages})


if __name__ == "__main__":
    unittest.main()
