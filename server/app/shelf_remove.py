"""Removes stories from the story shelf for good: their text, pictures, recordings and reported mark.

    python -m app.shelf_remove 0d353ebe 18ad499d              (shows what these ids would remove)
    python -m app.shelf_remove 0d353ebe 18ad499d --yes        (removes them)
    python -m app.shelf_remove --keep 7cb5ffae 11279abd --yes (removes every story but these)
    docker compose exec story python -m app.shelf_remove ...  (on the server)

An id is the one ``app.shelf_list`` prints in brackets (the first 8 characters are enough). Nothing is removed
without ``--yes``. The running server keeps its own list in memory, so restart it afterwards.
"""
import argparse
import sys

from .library import BLOCKED, ROOT, Shelved, Storage
from .models import FRIEND_LABEL
from .shelf_list import storage_from


def folders(storage: Storage) -> dict[str, str]:
    """Every shelved story's folder path (ending in "/") by its id."""
    out = {}
    for p in storage.list(ROOT):
        if p.endswith("/story.json"):
            folder = p.removesuffix("story.json")
            out[folder.rstrip("/").split("/")[-1]] = folder
    return out


def pick(ids: list[str], prefixes: list[str]) -> tuple[list[str], list[str]]:
    """The story each prefix names, and a message for every prefix that names none or more than one."""
    found, problems = [], []
    for prefix in prefixes:
        hits = [sid for sid in ids if sid.startswith(prefix)]
        if len(hits) == 1:
            found.append(hits[0])
        elif not hits:
            problems.append(f"«{prefix}»로 시작하는 이야기가 창고에 없습니다.")
        else:
            problems.append(f"«{prefix}»로 시작하는 이야기가 {len(hits)}편입니다. 더 길게 적어 주세요.")
    return found, problems


def line(storage: Storage, sid: str, folder: str) -> str:
    """One story as a line of the list."""
    try:
        s = Shelved.model_validate_json(storage.get(folder + "story.json") or b"")
    except Exception:
        return f"    (읽지 못함)  [{sid[:8]}]"
    return (f"    {s.meta.made}  {FRIEND_LABEL[s.meta.friend][0]}  {s.meta.minutes}분  {s.episode.title}  "
            f"[{sid[:8]}]")


def remove(storage: Storage, sid: str, folder: str) -> int:
    """Removes every file of one story and its reported mark; the number of files removed."""
    paths = storage.list(folder)
    for p in paths:
        storage.delete(p)
    storage.delete(f"{BLOCKED}{sid}.json")
    return len(paths)


def run(storage: Storage, ids: list[str], keep: list[str], yes: bool) -> tuple[int, str]:
    """The exit code and the text to print."""
    if bool(ids) == bool(keep):
        return 1, "지울 이야기의 id를 적거나, --keep 뒤에 남길 이야기의 id를 적어 주세요(둘 중 하나만)."
    shelf = folders(storage)
    named, problems = pick(sorted(shelf), keep or ids)
    if problems:
        # a mistyped id after --keep would remove the story it meant to keep, so nothing is removed at all
        return 1, "\n".join(problems + ["아무것도 지우지 않았습니다."])
    going = sorted(set(shelf) - set(named)) if keep else named
    staying = sorted(set(shelf) - set(going))
    out = [f"지울 이야기 {len(going)}편"] + [line(storage, sid, shelf[sid]) for sid in going]
    out += ["", f"남길 이야기 {len(staying)}편"] + [line(storage, sid, shelf[sid]) for sid in staying]
    if not yes:
        return 0, "\n".join(out + ["", "아직 지우지 않았습니다. 지우려면 같은 명령 끝에 --yes를 붙이세요."])
    files = sum(remove(storage, sid, shelf[sid]) for sid in going)
    out += ["", f"{len(going)}편(파일 {files}개)을 지웠습니다.",
            "서버는 목록을 메모리에 들고 있으니 다시 띄워야 반영됩니다: docker compose restart story"]
    return 0, "\n".join(out)


def main() -> int:
    parser = argparse.ArgumentParser(description="이야기 창고에서 이야기 지우기")
    parser.add_argument("ids", nargs="*", help="지울 이야기의 id (app.shelf_list가 대괄호 안에 보여 주는 값)")
    parser.add_argument("--keep", nargs="+", default=[], help="이 id의 이야기만 남기고 나머지를 모두 지움")
    parser.add_argument("--yes", action="store_true", help="실제로 지움 (없으면 목록만 보여 줌)")
    parser.add_argument("--dir", help="창고 폴더 (없으면 STORY_LIBRARY_BUCKET, STORY_LIBRARY_DIR 순서로 찾음)")
    args = parser.parse_args()
    storage = storage_from(args.dir)
    if storage is None:
        print("창고가 꺼져 있습니다: STORY_LIBRARY_BUCKET이나 STORY_LIBRARY_DIR이 없고 --dir도 주지 않았습니다.")
        return 1
    code, text = run(storage, args.ids, args.keep, args.yes)
    print(text)
    return code


if __name__ == "__main__":
    sys.exit(main())
