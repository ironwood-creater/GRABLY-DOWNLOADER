"""Settings from environment variables, named GRABLY_… (GRABLY_SECRET, GRABLY_MAX_MB, …).

The older GRABBLY_… names, from when the site was called Grabbly, still work, so a deployment that
set them keeps its settings. Only uses the standard library (server/site.py runs before installs).
"""
from __future__ import annotations

import os
from typing import Mapping, Optional


def setting(name: str, default: Optional[str] = None, environ: Optional[Mapping[str, str]] = None) -> Optional[str]:
    """GRABLY_<name>, else GRABBLY_<name>, else [default]. An empty value counts as not set."""
    environ = os.environ if environ is None else environ
    for prefix in ("GRABLY_", "GRABBLY_"):
        value = environ.get(prefix + name)
        if value:
            return value
    return default
