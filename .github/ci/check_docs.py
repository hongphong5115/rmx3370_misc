"""Check project guides, local links, translations and release references."""

import posixpath
import re
import subprocess
from html.parser import HTMLParser
from pathlib import Path
from urllib.parse import parse_qs, unquote, urlsplit

from markdown_it import MarkdownIt


REPOSITORY = "hongphong5115/rmx3370_misc"
PAGES = {
    "AGENTS.md", "docs/AI.md", "docs/vi/AI.md",
    "README.md", "README.vi.md", "THIRD-PARTY-NOTICES.md", "docs/README.md",
    "docs/VERIFY.md", "docs/vi/README.md", "docs/vi/VERIFY.md",
    ".github/CONTRIBUTING.md", ".github/SECURITY.md", ".github/CODE_OF_CONDUCT.md",
    ".github/RELEASING.md", ".github/SUPPORT.md",
}
# Keep translated prose in the opt-in guides.
VIETNAMESE = re.compile(r"[\u0103\u0111\u01a1\u01b0\u1ea0-\u1ef9]", re.IGNORECASE)
DOWNLOAD = re.compile(rf"https://github\.com/{REPOSITORY}/releases/download/([^/]+)/([^/?#]+)$")
MARKDOWN = MarkdownIt("commonmark").enable(["table", "strikethrough"])


class Page(HTMLParser):
    def __init__(self, text):
        super().__init__()
        self.links = []
        self.anchors = set()
        self.heading = None
        self.feed(MARKDOWN.render(text))
        self.close()

    def handle_starttag(self, tag, attrs):
        for key, value in attrs:
            if key in ("href", "src") and value is not None:
                self.links.append(value)
            if key in ("id", "name") and value:
                self.anchors.add(value)
        if re.fullmatch("h[1-6]", tag):
            self.heading = ""

    def handle_data(self, data):
        if self.heading is not None:
            self.heading += data

    def handle_endtag(self, tag):
        if self.heading is not None and re.fullmatch("h[1-6]", tag):
            base = re.sub(r"[^\w -]", "", self.heading.lower()).replace(" ", "-")
            slug = base
            index = 0
            while slug in self.anchors:
                index += 1
                slug = f"{base}-{index}"
            self.anchors.add(slug)
            self.heading = None


def local_target(page, link):
    url = urlsplit(link)
    path = unquote(url.path)
    if url.netloc == "github.com" and path.startswith(f"/{REPOSITORY}/"):
        route = path[len(REPOSITORY) + 2:]
        if route == "issues/new" and "template" in parse_qs(url.query):
            return ".github/ISSUE_TEMPLATE/" + parse_qs(url.query)["template"][0]
        if route.startswith("actions/workflows/"):
            return ".github/workflows/" + route.removeprefix("actions/workflows/")
        if route.startswith(("tree/main/", "blob/main/")):
            return route.split("/", 2)[2].rstrip("/")
    if url.netloc or url.scheme:
        return None
    if path.startswith("/"):
        return posixpath.normpath(path.lstrip("/"))
    return posixpath.normpath(posixpath.join(posixpath.dirname(page), path)) if path else page


def check_downloads(pages, texts, problems):
    def downloads(name):
        return {m.groups() for link in pages[name].links if (m := DOWNLOAD.fullmatch(link))}

    def hashes(name):
        return sorted(re.findall(r"^([a-fA-F0-9]{64}) +(\S+)$", texts[name], re.MULTILINE))

    manifest = hashes("docs/VERIFY.md")
    files = {name for _, name in manifest}
    if not manifest or len(files) != len(manifest) or manifest != hashes("docs/vi/VERIFY.md"):
        problems.append("The two verification guides need matching SHA-256 lines, one per file.")
    checksum = downloads("docs/VERIFY.md")
    if len(checksum) != 1 or checksum != downloads("docs/vi/VERIFY.md"):
        problems.append("Both verification guides must link to the same checksum manifest.")
        return
    tag, filename = next(iter(checksum))
    expected = {(tag, name) for name in files | {"SHA256SUMS.txt"}}
    if filename != "SHA256SUMS.txt" or any(downloads(p) != expected for p in ("README.md", "README.vi.md")):
        problems.append(f"Check the {tag} download links and filenames in both READMEs and guides.")


def check(tracked):
    missing = PAGES - tracked
    if missing:
        raise SystemExit("Missing guides: " + ", ".join(sorted(missing)))
    if Path("AGENTS.md").is_symlink():
        raise SystemExit("Keep AGENTS.md as a regular file for cross-platform checkouts.")
    directories = {"."}
    for name in tracked:
        directory = posixpath.dirname(name)
        while directory and directory not in directories:
            directories.add(directory)
            directory = posixpath.dirname(directory)

    problems = []
    pages = {}
    texts = {}
    for name in sorted(tracked):
        if not name.endswith((".md", ".yml", ".yaml")):
            continue
        if not (name.startswith((".agents/skills/", ".github/", "docs/", "modules/")) or name.count("/") <= 1):
            continue
        text = Path(name).read_text(encoding="utf-8")
        if not text.strip() or "\ufffd" in text:
            problems.append(f"{name}: empty file or damaged text")
        if name != "README.vi.md" and not name.startswith("docs/vi/") and VIETNAMESE.search(text):
            problems.append(f"{name}: move Vietnamese text to the translation")
        if name.endswith(".md"):
            pages[name] = Page(text)
            texts[name] = text

    total = 0
    for name, page in pages.items():
        for link in page.links:
            target = local_target(name, link)
            if target is None:
                continue
            total += 1
            if target not in tracked and target not in directories:
                problems.append(f"{name}: missing target {link}")
                continue
            anchor = unquote(urlsplit(link).fragment)
            if target in directories:
                target = posixpath.normpath(posixpath.join(target, "README.md"))
            if anchor and target in pages and anchor not in pages[target].anchors:
                problems.append(f"{name}: missing heading {link}")

    if "README.vi.md" not in pages["README.md"].links or "README.md" not in pages["README.vi.md"].links:
        problems.append("Both READMEs must link to the other language.")
    for page, translation in (("docs/AI.md", "docs/vi/AI.md"), ("docs/vi/AI.md", "docs/AI.md")):
        if not any(local_target(page, link) == translation for link in pages[page].links):
            problems.append(f"{page}: missing link to {translation}")
    check_downloads(pages, texts, problems)
    if problems:
        raise SystemExit("\n".join(problems))
    print(f"Checked {len(pages)} guides, {total} local links and the release references in both languages.")


if __name__ == "__main__":
    output = subprocess.check_output(["git", "ls-files", "-z"]).decode("utf-8")
    check(set(output.split("\0")) - {""})
