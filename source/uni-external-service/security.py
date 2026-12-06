"""Password hashing. (Replace SHA-256 with bcrypt/argon2 later; this is the only place to change.)"""
import hashlib


def hash_password(password: str) -> str:
    return hashlib.sha256(password.encode("utf-8")).hexdigest()
