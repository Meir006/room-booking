"""The university's weekly timetable, expanded into concrete 'taken times'.

This is what the university knows: which room is occupied when. It does NOT decide which
slots can be booked. That is the booking application's job.
"""
import datetime as dt
from collections import defaultdict
from dataclasses import dataclass
from typing import Iterable, List

DAY_NAMES = ("Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday")
MAX_RANGE_DAYS = 31


@dataclass(frozen=True)
class TakenTime:
    room_code: str
    day: dt.date
    start_time: dt.time
    end_time: dt.time


def expand_meetings(meetings: Iterable, start: dt.date, end: dt.date) -> List[TakenTime]:
    """Turn weekly class meetings into dated occupancy for start..end (both inclusive).

    meetings: objects with .room_code, .day_of_week (0 = Monday), .start_time, .end_time
    """
    by_weekday = defaultdict(list)
    for meeting in meetings:
        by_weekday[meeting.day_of_week].append(meeting)

    result = []
    day = start
    while day <= end:
        for meeting in by_weekday[day.weekday()]:
            result.append(TakenTime(meeting.room_code, day, meeting.start_time, meeting.end_time))
        day += dt.timedelta(days=1)

    result.sort(key=lambda taken: (taken.day, taken.room_code, taken.start_time))
    return result
