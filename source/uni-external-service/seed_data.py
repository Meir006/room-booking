"""Mock university data (plain Python, no database needed). seed.py loads this into the tables.

Time slots: classes start at :30 and last two 50-minute periods.
    S1 09:30-11:30   S2 11:30-13:30   S3 13:30-15:30   S4 15:30-17:30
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
    ("A201", 0, "09:30", "11:30", "Software Architecture and Design Patterns", "Prof. Smith", ["240107038"]),
    ("A201", 1, "10:30", "12:30", "Software Architecture and Design Patterns", "Prof. Smith", ["240107001"]),
    ("B101", 2, "11:30", "13:30", "Database Management Systems", "Dr. Alimov", ["240107038"]),
    ("C301", 4, "13:30", "15:30", "Web Development & APIs", "A. Nurlan", ["240107038"]),
    ("A101", 0, "09:30", "11:30", "Calculus I", "Dr. Ivanova", []),
    ("A101", 0, "13:30", "15:30", "Physics I", "Dr. Karim", []),
    ("A102", 1, "09:30", "11:30", "Linear Algebra", "Dr. Ivanova", []),
    ("B201", 2, "09:30", "11:30", "Operating Systems", "Dr. Omarov", []),
    ("B202", 3, "13:30", "15:30", "Computer Networks", "Dr. Omarov", []),
    ("C101", 3, "09:30", "11:30", "Discrete Mathematics", "Dr. Ivanova", []),
    ("C202", 4, "09:30", "11:30", "Algorithms", "Dr. Karim", []),

    # Information Systems cohort
    ("B102", 0, "13:30", "15:30", "English for IT", "Ms. Johnson", IS),
    ("A102", 1, "13:30", "15:30", "Business Process Modeling", "Dr. Alimov", IS),
    ("B201", 3, "11:30", "13:30", "Information Security", "Dr. Omarov", IS),
    ("C102", 3, "15:30", "17:30", "Project Management", "A. Nurlan", IS),

    # Computer Science cohort
    ("A102", 0, "11:30", "13:30", "Programming II", "Prof. Smith", CS),
    ("A202", 2, "09:30", "11:30", "Computer Architecture", "Dr. Karim", CS),
    ("A202", 2, "13:30", "15:30", "Data Structures", "Dr. Karim", CS),
    ("B102", 1, "13:30", "15:30", "Probability and Statistics", "Dr. Ivanova", CS),
    ("B102", 3, "09:30", "11:30", "Theory of Computation", "Dr. Ivanova", CS),
    ("C102", 4, "11:30", "13:30", "Machine Learning Basics", "Dr. Alimov", CS),

    # Software Engineering cohort
    ("B301", 0, "09:30", "11:30", "Requirements Engineering", "Prof. Smith", SE),
    ("B302", 0, "15:30", "17:30", "Software Testing", "A. Nurlan", SE),
    ("C201", 1, "11:30", "13:30", "Mobile Development", "A. Nurlan", SE),
    ("C302", 2, "13:30", "15:30", "DevOps Fundamentals", "Dr. Omarov", SE),
    ("A301", 3, "13:30", "15:30", "UI/UX Design", "Ms. Johnson", SE),
    ("A302", 4, "09:30", "11:30", "Software Metrics", "Prof. Smith", SE),

    # shared lecture for all three cohorts
    ("C301", 4, "15:30", "17:30", "Entrepreneurship", "Ms. Johnson", IS + CS + SE),

    # Information Systems cohort (more)
    ("B101", 0, "11:30", "13:30", "Enterprise Systems", "Dr. Serik", IS),
    ("A301", 1, "09:30", "11:30", "Data Analytics", "Ms. Kim", IS),
    ("C101", 1, "15:30", "17:30", "Business Ethics", "Prof. Abenov", IS),
    ("B202", 2, "09:30", "11:30", "IT Service Management", "Dr. Alimov", IS),
    ("A302", 2, "15:30", "17:30", "ERP Systems", "Ms. Kim", IS),
    ("C201", 3, "09:30", "11:30", "Database Administration", "Dr. Alimov", IS),
    ("B302", 3, "13:30", "15:30", "Cloud Computing", "Dr. Zhaksybekov", IS),
    ("A102", 4, "09:30", "11:30", "Digital Marketing", "Ms. Sarsenova", IS),

    # Computer Science cohort (more)
    ("C101", 0, "09:30", "11:30", "Numerical Methods", "Prof. Abenov", CS),
    ("B201", 0, "13:30", "15:30", "Database Systems", "Dr. Alimov", CS),
    ("A101", 0, "15:30", "17:30", "Operating Systems Lab", "Dr. Omarov", CS),
    ("C202", 2, "11:30", "13:30", "Computer Graphics", "Dr. Zhaksybekov", CS),
    ("B301", 2, "15:30", "17:30", "Artificial Intelligence", "Dr. Karim", CS),
    ("A101", 3, "11:30", "13:30", "Compilers", "Prof. Smith", CS),
    ("C302", 3, "15:30", "17:30", "Cryptography", "Dr. Omarov", CS),
    ("A202", 4, "13:30", "15:30", "Distributed Systems", "Dr. Karim", CS),

    # Software Engineering cohort (more)
    ("B102", 0, "11:30", "13:30", "Software Project Management", "Ms. Sarsenova", SE),
    ("A301", 0, "13:30", "15:30", "Object-Oriented Analysis", "Prof. Abenov", SE),
    ("B202", 1, "09:30", "11:30", "Cloud-Native Architecture", "Dr. Zhaksybekov", SE),
    ("C101", 1, "13:30", "15:30", "Secure Software Development", "Dr. Omarov", SE),
    ("A201", 2, "09:30", "11:30", "Human-Computer Interaction", "Ms. Kim", SE),
    ("C301", 2, "11:30", "13:30", "Agile Methodologies", "Ms. Sarsenova", SE),
    ("C202", 3, "09:30", "11:30", "Software Quality Assurance", "A. Nurlan", SE),
    ("A302", 3, "15:30", "17:30", "Technical Writing", "Ms. Johnson", SE),
    ("B201", 4, "11:30", "13:30", "Microservices", "Dr. Zhaksybekov", SE),

    # other faculties (no enrolled students, they only keep rooms busy)
    ("C201", 0, "09:30", "11:30", "Macroeconomics", "Dr. Tokpanov", []),
    ("C302", 0, "11:30", "13:30", "Technical Drawing", "Dr. Tokpanov", []),
    ("C201", 0, "13:30", "15:30", "Microeconomics", "Dr. Tokpanov", []),
    ("B301", 1, "09:30", "11:30", "Philosophy", "Prof. Rakhimov", []),
    ("A301", 1, "11:30", "13:30", "Kazakh Language", "Ms. Dauletova", []),
    ("A302", 3, "09:30", "11:30", "History of Kazakhstan", "Prof. Rakhimov", []),
    ("A202", 3, "15:30", "17:30", "Academic Writing", "Ms. Dauletova", []),
    ("B302", 4, "11:30", "13:30", "Statistics for Social Sciences", "Ms. Dauletova", []),
    ("B101", 4, "13:30", "15:30", "Physical Chemistry", "Prof. Rakhimov", []),
]