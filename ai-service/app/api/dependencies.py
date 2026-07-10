from typing import Annotated

from fastapi import Header, HTTPException, status

from app.core.config import get_settings
from app.core.security import safe_compare_token


async def require_internal_service(
    x_internal_service_token: Annotated[str | None, Header()] = None,
) -> None:
    expected = get_settings().internal_service_token.get_secret_value()
    if not safe_compare_token(x_internal_service_token, expected):
        raise HTTPException(status_code=status.HTTP_401_UNAUTHORIZED, detail="Invalid service token")

