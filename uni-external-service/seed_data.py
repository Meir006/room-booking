"""Mock university data (plain Python, no database needed). seed.py loads this into the tables.

Time slots: classes start at :30 and last two 50-minute periods.
    S1 09:30-11:20   S2 11:30-13:20   S3 13:30-15:20   S4 15:30-17:20
Days: 0 = Monday ... 4 = Friday.
"""

PASSWORD = "pass123"  # mock only; every new student uses it

# ---- students: (student_id, full_name, major, password) -------------------------------------
STUDENTS = [
    # original two accounts (kept as they were)
    ("240107038", "Jubanissov Daniyar", "Information Systems", "password123"),
    ("240107001", "Test Teammate", "Computer Science", "pass123"),
    # Information Systems
    ("240107010", "Aigerim Sadykova", "Information Systems", PASSWORD),
    ("240107011", "Nurzhan Bekov", "Information Systems", PASSWORD),
    ("240107012", "Madina Tulegenova", "Information Systems", PASSWORD),
    ("240107013", "Alikhan Zhumabek", "Information Systems", PASSWORD),
    ("240107014", "Dana Ospanova", "Information Systems", PASSWORD),
    # Computer Science
    ("240107002", "Yerlan Kassymov", "Computer Science", PASSWORD),
    ("240107003", "Aruzhan Nurpeisova", "Computer Science", PASSWORD),
    ("240107004", "Timur Abdrakhmanov", "Computer Science", PASSWORD),
    ("240107005", "Samal Kenzhebayeva", "Computer Science", PASSWORD),
    ("240107006", "Dias Mukhametov", "Computer Science", PASSWORD),
    ("240107007", "Zhansaya Iskakova", "Computer Science", PASSWORD),
    ("240107008", "Arman Seitkali", "Computer Science", PASSWORD),
    ("240107009", "Kamila Rakhimova", "Computer Science", PASSWORD),
    # Software Engineering
    ("240107015", "Bauyrzhan Omarov", "Software Engineering", PASSWORD),
    ("240107016", "Aliya Smagulova", "Software Engineering", PASSWORD),
    ("240107017", "Rustem Dauletov", "Software Engineering", PASSWORD),
    ("240107018", "Medet Aitbayev", "Software Engineering", PASSWORD),
    ("240107019", "Lyazzat Zhaksylykova", "Software Engineering", PASSWORD),
    ("240107020", "Nursultan Amanov", "Software Engineering", PASSWORD),
    ("240107021", "Ainur Baimukhanova", "Software Engineering", PASSWORD),
]

IS = ["240107038", "240107010", "240107011", "240107012", "240107013", "240107014"]
CS = ["240107001"] + [f"2401070{n:02d}" for n in range(2, 10)]
SE = [f"2401070{n:02d}" for n in range(15, 22)]

# ---- rooms: A101 ... C302 (3 blocks x 3 floors x 2 rooms) -----------------------------------
ROOMS = [(f"{b}{f}{n:02d}", b, f) for b in "ABC" for f in (1, 2, 3) for n in (1, 2)]

# ---- classes: (room, weekday, start, end, course, instructor, enrolled student ids) ----------
CLASSES = [
    # original classes (kept as they were)
    ("A201", 0, "09:30", "11:20", "Software Architecture and Design Patterns", "Prof. Smith", ["240107038"]),
    ("A201", 1, "10:30", "12:20", "Software Architecture and Design Patterns", "Prof. Smith", ["240107001"]),
    ("B101", 2, "11:30", "13:20", "Database Management Systems", "Dr. Alimov", ["240107038"]),
    ("C301", 4, "13:30", "15:20", "Web Development & APIs", "A. Nurlan", ["240107038"]),
    ("A101", 0, "09:30", "11:20", "Calculus I", "Dr. Ivanova", []),
    ("A101", 0, "13:30", "15:20", "Physics I", "Dr. Karim", []),
    ("A102", 1, "09:30", "11:20", "Linear Algebra", "Dr. Ivanova", []),
    ("B201", 2, "09:30", "11:20", "Operating Systems", "Dr. Omarov", []),
    ("B202", 3, "13:30", "15:20", "Computer Networks", "Dr. Omarov", []),
    ("C101", 3, "09:30", "11:20", "Discrete Mathematics", "Dr. Ivanova", []),
    ("C202", 4, "09:30", "11:20", "Algorithms", "Dr. Karim", []),

    # Information Systems cohort
    ("B102", 0, "13:30", "15:20", "English for IT", "Ms. Johnson", IS),
    ("A102", 1, "13:30", "15:20", "Business Process Modeling", "Dr. Alimov", IS),
    ("B201", 3, "11:30", "13:20", "Information Security", "Dr. Omarov", IS),
    ("C102", 3, "15:30", "17:20", "Project Management", "A. Nurlan", IS),

    # Computer Science cohort
    ("A102", 0, "11:30", "13:20", "Programming II", "Prof. Smith", CS),
    ("A202", 2, "09:30", "11:20", "Computer Architecture", "Dr. Karim", CS),
    ("A202", 2, "13:30", "15:20", "Data Structures", "Dr. Karim", CS),
    ("B102", 1, "13:30", "15:20", "Probability and Statistics", "Dr. Ivanova", CS),
    ("B102", 3, "09:30", "11:20", "Theory of Computation", "Dr. Ivanova", CS),
    ("C102", 4, "11:30", "13:20", "Machine Learning Basics", "Dr. Alimov", CS),

    # Software Engineering cohort
    ("B301", 0, "09:30", "11:20", "Requirements Engineering", "Prof. Smith", SE),
    ("B302", 0, "15:30", "17:20", "Software Testing", "A. Nurlan", SE),
    ("C201", 1, "11:30", "13:20", "Mobile Development", "A. Nurlan", SE),
    ("C302", 2, "13:30", "15:20", "DevOps Fundamentals", "Dr. Omarov", SE),
    ("A301", 3, "13:30", "15:20", "UI/UX Design", "Ms. Johnson", SE),
    ("A302", 4, "09:30", "11:20", "Software Metrics", "Prof. Smith", SE),

    # shared lecture for all three cohorts
    ("C301", 4, "15:30", "17:20", "Entrepreneurship", "Ms. Johnson", IS + CS + SE),
]