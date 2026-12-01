"""app/shelf_remove.py: stories taken off the shelf for good, by id or by the ids to keep."""
from app.library import FolderStorage, Library, S3Storage
from app.shelf_remove import run
from tests.test_library import FakeS3
from tests.test_library_api import story
from tests.test_library_wish import stocked, wished

A, B, C = "a" * 32, "b" * 32, "c" * 32


def shelf(tmp_path):
    """Three stories; A has a picture and a recording, C was reported."""
    lib = stocked(tmp_path, wished(A), wished(B), story(C))
    base = tmp_path / "shelf" / wished(A).cell.path() / A
    for name in ("img/cover.webp", "voice/k1.wav"):
        (base / name).parent.mkdir(parents=True, exist_ok=True)
        (base / name).write_bytes(b"x")
    lib.block(C, "OTHER", "1.1.1.1")
    return FolderStorage(tmp_path / "shelf")


def left(tmp_path):
    """The ids a server started now would index."""
    lib = Library(FolderStorage(tmp_path / "shelf"))
    lib.load()
    return sorted(lib.stories)


def test_nothing_is_removed_without_yes(tmp_path):
    storage = shelf(tmp_path)
    code, text = run(storage, [A[:8]], [], yes=False)
    assert code == 0 and "지울 이야기 1편" in text and "남길 이야기 2편" in text and "아직 지우지 않았습니다" in text
    assert left(tmp_path) == [A, B]


def test_a_named_story_goes_with_its_pictures_and_recordings(tmp_path):
    storage = shelf(tmp_path)
    code, text = run(storage, [A[:8]], [], yes=True)
    assert code == 0 and "1편(파일 4개)을 지웠습니다" in text
    assert left(tmp_path) == [B] and not [p for p in storage.list("library/") if A in p]


def test_keep_removes_every_other_story_and_its_reported_mark(tmp_path):
    storage = shelf(tmp_path)
    code, text = run(storage, [], [B[:8]], yes=True)
    assert code == 0 and "2편" in text
    assert left(tmp_path) == [B] and storage.list("blocked/") == []
    # the folders of the removed stories are gone, the kept one is whole
    cell = tmp_path / "shelf" / wished(A).cell.path()
    assert not (cell / A).exists() and not (tmp_path / "shelf" / story(C).cell.path() / C).exists()
    assert {p.name for p in (cell / B).iterdir()} == {"story.json", "draft.json"}


def test_an_id_that_names_no_story_stops_everything(tmp_path):
    storage = shelf(tmp_path)
    code, text = run(storage, [], [B[:8], "ffffffff"], yes=True)
    assert code == 1 and "ffffffff" in text and "아무것도 지우지 않았습니다" in text
    assert left(tmp_path) == [A, B]


def test_ids_and_keep_cannot_be_mixed_or_both_left_out(tmp_path):
    storage = shelf(tmp_path)
    assert run(storage, [A[:8]], [B[:8]], yes=True)[0] == 1 and run(storage, [], [], yes=True)[0] == 1
    assert left(tmp_path) == [A, B]


def test_s3_storage_deletes_under_its_prefix():
    class Deleting(FakeS3):
        def delete_object(self, Bucket, Key):
            self.objects.pop(Key, None)
    c = Deleting()
    s = S3Storage("bucket", "pre", client=c)
    s.put("library/x.json", b"1", "application/json")
    s.delete("library/x.json")
    s.delete("library/none.json")
    assert c.keys == []
