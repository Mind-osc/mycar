#!/usr/bin/env python3
"""Collects what the stats page can't read by itself, for the Stats workflow.

The workflow then puts forum.json and history.json in one file and encrypts it with the page's
passphrase (the STATS_KEY secret), so only the owner can read the page.

The page (index.html beside this file) reads GitHub live from the browser. Two things it can't:
- the GrapheneOS forum, which refuses requests from other sites' pages: this script copies the
  myCar thread, and the other threads that talk about myCar, into forum.json;
- the history of the download counts, which GitHub doesn't keep: this script adds the counts of
  this run to history.json, so the page can draw how they grow.

Usage: collect.py --history <previous history.json, or a missing file> --out <folder>
Only the standard library: the workflow runs it with the runner's Python.
"""

import argparse
import datetime
import html
import json
import os
import re
import time
import urllib.parse
import urllib.request

FORUM = "https://discuss.grapheneos.org"
MAIN_THREAD = 43158
OWNER = "SirioNero"
REPO = "SirioNero/MyCar"
AGENT = "mycar-stats (+https://github.com/SirioNero/MyCar)"
# Other threads that mention myCar: only those with a post in the last OTHER_DAYS days, at most
# OTHER_MAX of them.
OTHER_DAYS = 90
OTHER_MAX = 8
# History: every run of the last KEEP_ALL_DAYS days, then one a day.
KEEP_ALL_DAYS = 7
RECENT_TAGS = 6
TEXT_MAX = 700


def get_json(url, headers=None):
    request = urllib.request.Request(url, headers={"User-Agent": AGENT, "Accept": "application/json", **(headers or {})})
    for attempt in range(4):
        try:
            with urllib.request.urlopen(request, timeout=30) as response:
                return json.load(response)
        except Exception as error:  # Network or server hiccup: try again, then give up.
            if attempt == 3:
                raise
            print(f"retry {url}: {error}")
            time.sleep(3 * (attempt + 1))


def now_iso():
    return datetime.datetime.now(datetime.timezone.utc).strftime("%Y-%m-%dT%H:%M:%SZ")


MENTION = re.compile(r'<a [^>]*class="(PostMention|UserMention)"[^>]*>(.*?)</a>', re.S)
POST_ID = re.compile(r'data-id="(\d+)"')
USER_HREF = re.compile(r'href="[^"]*/u/([^"/?#]+)"')


def plain(fragment):
    fragment = re.sub(r"<blockquote.*?</blockquote>", " ", fragment, flags=re.S)
    fragment = re.sub(r"<[^>]+>", " ", fragment)
    return re.sub(r"\s+", " ", html.unescape(fragment)).strip()


def slim(post, users, keep_text):
    attributes = post["attributes"]
    content = attributes.get("contentHtml") or ""
    mentioned_posts, mentioned_users = [], []
    for match in MENTION.finditer(content):
        tag = match.group(0)
        if match.group(1) == "PostMention":
            found = POST_ID.search(tag)
            if found:
                mentioned_posts.append(found.group(1))
        else:
            found = USER_HREF.search(tag)
            name = urllib.parse.unquote(found.group(1)) if found else plain(match.group(2)).lstrip("@")
            mentioned_users.append(name)
    text = plain(MENTION.sub(" ", content))
    user_id = ((post.get("relationships") or {}).get("user") or {}).get("data") or {}
    slimmed = {
        "n": attributes["number"],
        "id": post["id"],
        "at": attributes["createdAt"],
        "user": users.get(user_id.get("id"), "?"),
        "mp": mentioned_posts,
        "mu": mentioned_users,
        "my": "mycar" in text.lower(),
    }
    if keep_text or slimmed["my"] or OWNER in mentioned_users:
        slimmed["text"] = text[:TEXT_MAX] + ("…" if len(text) > TEXT_MAX else "")
    return slimmed


def thread_posts(discussion, keep_text):
    posts, users, offset = [], {}, 0
    while True:
        query = urllib.parse.urlencode({
            "filter[discussion]": discussion, "page[offset]": offset, "page[limit]": 50, "sort": "number",
        })
        page = get_json(f"{FORUM}/api/posts?{query}")
        for item in page.get("included", []):
            if item["type"] == "users":
                users[item["id"]] = item["attributes"].get("username")
        batch = [p for p in page.get("data", []) if p["type"] == "posts"]
        posts += [p for p in batch if p["attributes"].get("contentType") == "comment"]
        if len(batch) < 50:
            break
        offset += 50
    return [slim(p, users, keep_text) for p in posts]


def forum():
    cutoff = datetime.datetime.now(datetime.timezone.utc) - datetime.timedelta(days=OTHER_DAYS)
    found = get_json(f"{FORUM}/api/discussions?" + urllib.parse.urlencode({"filter[q]": "mycar", "page[limit]": 30}))
    threads = []
    main = get_json(f"{FORUM}/api/discussions/{MAIN_THREAD}")["data"]["attributes"]
    threads.append({"id": str(MAIN_THREAD), "title": main["title"], "slug": main["slug"], "main": True})
    for item in found.get("data", []):
        attributes = item["attributes"]
        last = attributes.get("lastPostedAt")
        if item["id"] == str(MAIN_THREAD) or not last:
            continue
        if datetime.datetime.fromisoformat(last.replace("Z", "+00:00")) < cutoff:
            continue
        threads.append({"id": item["id"], "title": attributes["title"], "slug": attributes["slug"], "main": False})
        if len(threads) > OTHER_MAX:
            break
    for thread in threads:
        thread["posts"] = thread_posts(thread["id"], thread["main"])
        print(f"forum: {thread['slug'][:60]}: {len(thread['posts'])} posts")
    return {"fetchedAt": now_iso(), "owner": OWNER, "base": FORUM, "threads": threads}


def releases():
    token = os.environ.get("GITHUB_TOKEN")
    headers = {"Authorization": f"Bearer {token}"} if token else {}
    found, page = [], 1
    while True:
        batch = get_json(f"https://api.github.com/repos/{REPO}/releases?per_page=100&page={page}", headers)
        found += batch
        if len(batch) < 100:
            break
        page += 1
    out = []
    for release in found:
        if release.get("draft"):
            continue
        apks = [a for a in release.get("assets", []) if a["name"].endswith(".apk")]
        out.append({
            "tag": release["tag_name"],
            "published": release["published_at"],
            "downloads": sum(a["download_count"] for a in apks),
        })
    out.sort(key=lambda r: r["published"])
    return out


def thinned(snapshots, now):
    """Every snapshot of the last KEEP_ALL_DAYS days, then the last one of each day."""
    recent_from = now - datetime.timedelta(days=KEEP_ALL_DAYS)
    by_day, kept = {}, []
    for snapshot in snapshots:
        at = datetime.datetime.fromisoformat(snapshot["at"].replace("Z", "+00:00"))
        if at >= recent_from:
            kept.append(snapshot)
        else:
            by_day[at.date()] = snapshot
    return [by_day[d] for d in sorted(by_day)] + kept


def history(previous_path, current):
    try:
        with open(previous_path) as previous:
            old = json.load(previous)
    except (OSError, ValueError):
        old = {}
    snapshots = old.get("snapshots", [])
    recent = current[-RECENT_TAGS:]
    snapshots.append({
        "at": now_iso(),
        "total": sum(r["downloads"] for r in current),
        "c": {r["tag"]: r["downloads"] for r in recent},
    })
    now = datetime.datetime.now(datetime.timezone.utc)
    return {"updatedAt": now_iso(), "releases": current, "snapshots": thinned(snapshots, now)}


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--history", required=True)
    parser.add_argument("--out", required=True)
    args = parser.parse_args()
    os.makedirs(args.out, exist_ok=True)
    current = releases()
    kept = history(args.history, current)  # Read before writing: the two paths may be the same file.
    with open(os.path.join(args.out, "history.json"), "w") as out:
        json.dump(kept, out, separators=(",", ":"))
    print(f"releases: {len(current)}, total {sum(r['downloads'] for r in current)}")
    # The forum is written even if it fails, empty with the reason, so the page says so.
    try:
        data = forum()
    except Exception as error:
        data = {"fetchedAt": now_iso(), "owner": OWNER, "base": FORUM, "threads": [], "error": str(error)[:200]}
        print(f"forum failed: {error}")
    with open(os.path.join(args.out, "forum.json"), "w") as out:
        json.dump(data, out, separators=(",", ":"), ensure_ascii=False)


if __name__ == "__main__":
    main()
