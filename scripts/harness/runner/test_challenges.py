import unittest

from challenges import challenge_history, completed
from test_personal_records import screen


class ChallengeTest(unittest.TestCase):
    def test_completion_requires_exact_target(self):
        target = ("Summit", "Completed", "10 / 10 · 100.0%")
        hero = ("Challenge complete!", "You reached 10 of 10.")
        self.assertTrue(completed(*screen(target, hero)))
        self.assertFalse(completed(*screen(("Summit", "Completed and exceeded", "11 / 10 · 110.0%"), hero)))
        self.assertFalse(completed(*screen(target, ("Challenge complete!", "You reached 4 of 10."))))

    def test_final_increment_is_the_completion_action(self):
        created = ('You created the challenge "Summit".', "Target: 10 total.")
        logged = 'You logged progress for "Summit".'
        finished = 'You completed the challenge "Summit".'
        first = "Added 4 on Dec 30, 2026."
        last = "Added 6 on Dec 30, 2026."

        def matches(*rows):
            return challenge_history(*screen(("Activity Log",), created, *rows))

        self.assertTrue(matches((finished, last), (logged, first)))
        self.assertFalse(matches((logged, last), (logged, first)))
        self.assertFalse(matches((finished, first), (logged, last)))
        self.assertFalse(matches((finished, last), (logged, last), (logged, first)))
