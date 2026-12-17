// Rules of the stats page that don't touch the page: who is waiting for an answer, and the
// numbers of the charts. Also loaded by Node for a quick check (module.exports at the end).
(function (root) {
  'use strict';

  const BOTS = /\[bot\]$|^github-actions$|^dependabot/i;
  const THANKS = /\b(thanks?|thank you|thx|grazie|danke|merci|gracias|obrigad[oa]|great|awesome|perfect|excellent|amazing|love it|cool|nice|neat|works (now|fine|great|well|perfectly)|solved|fixed|no issues)\b/i;
  const QUESTION = /\?|\b(how|why|what|when|where|which|could you|can you|would you|is there|does it|do you)\b/i;
  const PROBLEM = /\b(not work|doesn'?t work|does not|didn'?t|won'?t|can'?t|cannot|crash|error|fail|issue|problem|bug|disconnect|black screen|no sound|silent|crackl)/i;

  /** A short message that thanks or confirms, with no question or problem in it. */
  function isThanks(text) {
    const t = String(text || '').replace(/https?:\/\/\S+/g, '').trim();
    if (!t || t.length > 260) return false;
    return THANKS.test(t) && !QUESTION.test(t) && !PROBLEM.test(t);
  }

  const time = (s) => Date.parse(s);

  /**
   * The forum: a post by someone else waits for an answer until the owner writes a later post
   * that mentions its author (@name) or replies to one of their posts. In the main thread every
   * post counts; in the other threads only those that name myCar or mention the owner.
   */
  function forumPending(forum, days) {
    const owner = forum.owner;
    const out = [];
    const from = Date.now() - (days || 120) * 864e5;
    for (const thread of forum.threads || []) {
      const posts = [...thread.posts].sort((a, b) => a.n - b.n);
      const byId = new Map(posts.map((p) => [p.id, p]));
      const answered = new Map();
      for (const p of posts) {
        if (p.user !== owner) continue;
        const names = new Set(p.mu);
        for (const id of p.mp) if (byId.has(id)) names.add(byId.get(id).user);
        for (const name of names) answered.set(name, Math.max(answered.get(name) || 0, time(p.at)));
      }
      const groups = new Map();
      for (const p of posts) {
        if (p.user === owner || time(p.at) < from) continue;
        if (time(p.at) <= (answered.get(p.user) || 0)) continue;
        const toOwner = p.mu.includes(owner) || p.mp.some((id) => byId.has(id) && byId.get(id).user === owner);
        if (!thread.main && !p.my && !toOwner) continue;
        const others = new Set(p.mu.filter((u) => u !== owner && u !== p.user));
        for (const id of p.mp) {
          const target = byId.get(id);
          if (target && target.user !== owner && target.user !== p.user) others.add(target.user);
        }
        const g = groups.get(p.user) || { source: 'forum', thread, user: p.user, posts: [], to: new Set(), toOwner: false };
        g.posts.push(p);
        others.forEach((u) => g.to.add(u));
        g.toOwner = g.toOwner || toOwner;
        groups.set(p.user, g);
      }
      for (const g of groups.values()) {
        const last = g.posts[g.posts.length - 1];
        const kind = !thread.main ? 'mention' : (g.posts.every((p) => isThanks(p.text)) ? 'thanks' : 'reply');
        out.push({
          source: 'forum', kind, user: g.user, at: last.at, text: last.text || '',
          count: g.posts.length, to: [...g.to], toOwner: g.toOwner,
          where: thread.title, main: thread.main,
          url: `${forum.base}/d/${thread.id}/${last.n}`,
        });
      }
    }
    return out;
  }

  /**
   * GitHub: an issue or pull request waits for an answer when its last message (the opening
   * one counts) is from someone else and came after it was closed, if it was. When the owner
   * wrote last and it's still open, it waits for the other person.
   */
  function githubPending(issues, comments, owner, releases) {
    const byIssue = new Map();
    for (const c of comments) {
      const n = Number(String(c.issue_url).split('/').pop());
      if (!byIssue.has(n)) byIssue.set(n, []);
      byIssue.get(n).push(c);
    }
    const pending = [];
    const waiting = [];
    for (const issue of issues) {
      const thread = [{ by: issue.user.login, at: issue.created_at, text: issue.body || '' }]
        .concat((byIssue.get(issue.number) || []).map((c) => ({ by: c.user.login, at: c.created_at, text: c.body || '' })))
        .filter((m) => !BOTS.test(m.by))
        .sort((a, b) => time(a.at) - time(b.at));
      if (!thread.some((m) => m.by !== owner)) continue;
      const last = thread[thread.length - 1];
      const pr = Boolean(issue.pull_request);
      const base = { source: 'github', number: issue.number, pr, where: issue.title, url: issue.html_url, author: issue.user.login };
      if (last.by !== owner) {
        if (issue.state === 'closed' && time(last.at) <= time(issue.closed_at)) continue;
        if (pr && issue.state === 'closed') continue;
        const opening = thread.length === 1;
        pending.push(Object.assign(base, {
          kind: !opening && isThanks(last.text) ? 'thanks' : 'reply',
          user: last.by, at: last.at, text: last.text, count: 1, opening,
        }));
      } else if (issue.state === 'open') {
        const promised = (last.text.match(/\b(\d+\.\d+\.\d+)\b[^.\n]{0,40}\bcoming shortly\b/i) || [])[1];
        const out = promised && (releases || []).find((r) => r.tag.replace(/^v/, '').replace(/-alpha$/, '') === promised && time(r.published) > time(last.at));
        waiting.push(Object.assign(base, {
          kind: 'waiting', user: issue.user.login, at: last.at, text: last.text,
          released: out ? promised : null,
        }));
      }
    }
    return { pending, waiting };
  }

  /** New downloads per day, from the last snapshot of each day (the first day has none). */
  function perDay(snapshots) {
    const days = new Map();
    for (const s of snapshots) days.set(localDay(s.at), s);
    const list = [...days.entries()].sort((a, b) => (a[0] < b[0] ? -1 : 1));
    const out = [];
    for (let i = 1; i < list.length; i++) {
      out.push({ day: list[i][0], at: list[i][1].at, value: Math.max(0, list[i][1].total - list[i - 1][1].total) });
    }
    return out;
  }

  function localDay(iso) {
    const d = new Date(iso);
    return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`;
  }

  /** The releases as the API gives them, down to what the page draws, oldest first. */
  function releaseRows(api) {
    return api.filter((r) => !r.draft).map((r) => ({
      tag: r.tag_name,
      published: r.published_at,
      downloads: r.assets.filter((a) => a.name.endsWith('.apk')).reduce((s, a) => s + a.download_count, 0),
    })).sort((a, b) => time(a.published) - time(b.published));
  }

  const api = { isThanks, forumPending, githubPending, perDay, releaseRows, localDay };
  if (typeof module !== 'undefined') module.exports = api;
  else root.MyCarStats = api;
})(this);
