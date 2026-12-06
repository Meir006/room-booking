"""Tests for expanding the weekly timetable into dated taken times. No database needed."""
import datetime as dt
from types import SimpleNamespace

from timetable import expand_meetings


def t(text: str) -> dt.time:
    return dt.time.fromisoformat(text)


def meeting(room_code, weekday, start="09:30", end="11:20"):
    return SimpleNamespace(room_code=room_code, day_of_week=weekday,
                           start_time=t(start), end_time=t(end))


MONDAY = dt.date(2026, 12, 7)


def test_weekly_meeting_appears_on_each_matching_date():
    result = expand_meetings([meeting("A101", 0)], MONDAY, MONDAY + dt.timedelta(days=14))
    assert [r.day for r in result] == [dt.date(2026, 12, 7), dt.date(2026, 12, 14), dt.date(2026, 12, 21)]


def test_range_is_inclusive_on_both_ends():
    result = expand_meetings([meeting("A101", 0), meeting("A101", 1)], MONDAY, MONDAY + dt.timedelta(days=1))
    assert [r.day for r in result] == [MONDAY, MONDAY + dt.timedelta(days=1)]


def test_other_weekdays_are_ignored():
    assert expand_meetings([meeting("A101", 2)], MONDAY, MONDAY + dt.timedelta(days=1)) == []


def test_times_and_room_are_copied():
    taken = expand_meetings([meeting("B202", 0, "13:30", "15:20")], MONDAY, MONDAY)[0]
    assert (taken.room_code, taken.start_time, taken.end_time) == ("B202", t("13:30"), t("15:20"))


def test_result_is_sorted_by_day_then_room_then_time():
    meetings = [meeting("B101", 0, "13:30", "15:20"), meeting("A101", 0, "13:30", "15:20"),
                meeting("A101", 0, "09:30", "11:20")]
    result = expand_meetings(meetings, MONDAY, MONDAY)
    assert [(r.room_code, r.start_time.strftime("%H:%M")) for r in result] == [
        ("A101", "09:30"), ("A101", "13:30"), ("B101", "13:30")]


def test_weekends_are_reported_as_they_are():
    # the university reports facts; the booking app decides that weekends have no slots
    saturday = dt.date(2026, 12, 5)
    assert len(expand_meetings([meeting("A101", 5)], saturday, saturday)) == 1


def test_no_meetings_gives_empty_list():
    assert expand_meetings([], MONDAY, MONDAY + dt.timedelta(days=6)) == []
