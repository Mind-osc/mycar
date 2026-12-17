#!/usr/bin/env python3
"""
A music service's sign-in, its first step tried for real through the devtools protocol (CDP): a
made-up address (example.com, never an account) in the first field, the Continue button pressed as a
finger would, and what the page does next - its next step, its "Oops! Something went wrong", or
nothing - with what went wrong on the way (failed answers, the page's errors) and what the web engine
says it is (user agent, client hints, WebAuthn, window.chrome, X-Requested-With). Issue #47: Spotify's
sign-in in myCar stops at "Oops" after the address, where the phone's browser goes on.

Each variant gives the page another identity before loading it again (Emulation.setUserAgentOverride),
so one run compares myCar as it is with a desktop identity whose client hints agree, a phone browser's
and the WebView's own. The same script drives the runner's Chrome as a control: if that stops at "Oops"
too, the runner's address is the reason, not the web engine.

Usage: signin-continue.py http://127.0.0.1:<port> <out prefix> <sign-in address> <variant>...
Variants: app (no override), desktop (myCar's desktop UA with Linux client hints), phone (a phone
browser's UA and hints), phone-wv (the phone browser's UA with WebView's own brands: what a WebView
too old for client hints of its own gets), webview (the engine's own UA, "wv" and all). "+keep" after
a variant keeps the cookies of the one before (a sign-in tried again after a failed one). google and
facebook press "Continue with Google/Facebook" as the app is, and try that site's first step.
Prints only numbers, answer codes, hosts and paths, and the page's own short messages.
"""
import base64
import json
import re
import sys
import time
import urllib.parse
import urllib.request

import websocket  # websocket-client

EMAIL = "mycar.signin.check@example.com"

FINGER = r"""(async () => {
  const d = navigator.userAgentData;
  let high = null;
  try { if (d) high = await d.getHighEntropyValues(['platform', 'platformVersion', 'model', 'architecture', 'fullVersionList']); }
  catch (e) { high = 'error: ' + e; }
  return JSON.stringify({ ua: navigator.userAgent, platform: navigator.platform,
    uaData: d ? { brands: d.brands, mobile: d.mobile, platform: d.platform } : null, high,
    chrome: typeof window.chrome, webdriver: navigator.webdriver, touch: navigator.maxTouchPoints,
    publicKeyCredential: typeof window.PublicKeyCredential, credentials: typeof navigator.credentials,
    cookieEnabled: navigator.cookieEnabled, languages: navigator.languages });
})()"""

FIELD = r"""(() => {
  const f = document.querySelector('input#login-username, input[type=email], input[name=username], input[autocomplete=username], input:not([type=hidden])');
  if (!f) return null;
  f.scrollIntoView({ block: 'center' });
  const r = f.getBoundingClientRect();
  return JSON.stringify({ at: [r.left + r.width / 2, r.top + r.height / 2], id: f.id || f.name || f.type });
})()"""

BUTTON = r"""(() => {
  const shown = [...document.querySelectorAll('button')].filter(b => b.offsetParent !== null);
  const b = document.querySelector('button[data-testid=login-button]') ||
    shown.find(b => /continue|next|log ?in|sign ?in/i.test(b.innerText)) || document.querySelector('button[type=submit]');
  if (!b) return null;
  b.scrollIntoView({ block: 'center' });
  const r = b.getBoundingClientRect();
  const top = document.elementFromPoint(r.left + r.width / 2, r.top + r.height / 2);
  return JSON.stringify({ at: [r.left + r.width / 2, r.top + r.height / 2], text: b.innerText.trim().slice(0, 40),
    testid: b.getAttribute('data-testid'), covered: !(top === b || b.contains(top)) });
})()"""

STATE = r"""(() => {
  const text = (document.body ? document.body.innerText : '').replace(/\s+/g, ' ').trim();
  const inputs = [...document.querySelectorAll('input:not([type=hidden])')].filter(i => i.offsetParent !== null)
    .map(i => i.type + (i.autocomplete ? ':' + i.autocomplete : ''));
  const field = document.querySelector('input#login-username, input[type=email], input[name=username]');
  return JSON.stringify({ at: location.origin + location.pathname, oops: /oops|something went wrong/i.test(text),
    inputs, value: field ? field.value.length : null, text: text.slice(0, 300) });
})()"""

WATCHED = re.compile(r"recaptcha|gstatic|google\.com|challenge|arkose|funcaptcha|hcaptcha|captcha", re.I)


def short(url):
    p = urllib.parse.urlsplit(url or "")
    return (p.netloc + p.path)[:120]


class Page:
    def __init__(self, url):
        self.ws = websocket.create_connection(url, timeout=60, suppress_origin=True)
        self.n = 0
        self.events = []
        self.overridden = False

    def call(self, method, params=None):
        self.n += 1
        self.ws.send(json.dumps({"id": self.n, "method": method, "params": params or {}}))
        while True:
            m = json.loads(self.ws.recv())
            if m.get("id") == self.n:
                return m
            if "method" in m:
                self.events.append(m)

    def pump(self, seconds):
        """Events for a while, without a call of ours."""
        end = time.time() + seconds
        while time.time() < end:
            self.ws.settimeout(max(0.05, end - time.time()))
            try:
                m = json.loads(self.ws.recv())
                if "method" in m:
                    self.events.append(m)
            except websocket.WebSocketTimeoutException:
                pass
        self.ws.settimeout(60)

    def value(self, expression, wait=False):
        r = self.call("Runtime.evaluate", {"expression": expression, "returnByValue": True, "awaitPromise": wait})
        return r.get("result", {}).get("result", {}).get("value")

    def tap(self, x, y):
        for kind in ("mouseMoved", "mousePressed", "mouseReleased"):
            self.call("Input.dispatchMouseEvent", {"type": kind, "x": x, "y": y, "button": "left", "clickCount": 1})
            time.sleep(0.05)

    def shot(self, path):
        data = self.call("Page.captureScreenshot", {"format": "png"}).get("result", {}).get("data")
        if data:
            with open(path, "wb") as f:
                f.write(base64.b64decode(data))


def identity(variant, ua, default_ua):
    """The override for a variant: None for none."""
    major = (re.search(r"Chrome/(\d+)", ua) or re.search(r"Chrome/(\d+)", default_ua or "") or [None, "140"])[1]
    full = (re.search(r"Chrome/([\d.]+)", default_ua or "") or re.search(r"Chrome/([\d.]+)", ua) or [None, major + ".0.0.0"])[1]
    brands = [{"brand": "Chromium", "version": major}, {"brand": "Google Chrome", "version": major},
              {"brand": "Not_A Brand", "version": "24"}]
    full_list = [{"brand": "Chromium", "version": full}, {"brand": "Google Chrome", "version": full},
                 {"brand": "Not_A Brand", "version": "24.0.0.0"}]
    if variant == "desktop":
        desktop = re.sub(r"HeadlessChrome", "Chrome", ua)
        if "X11; Linux x86_64" not in desktop:
            desktop = f"Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/{major}.0.0.0 Safari/537.36"
        return {"userAgent": desktop, "platform": "Linux x86_64", "userAgentMetadata": {
            "brands": brands, "fullVersionList": full_list, "fullVersion": full, "platform": "Linux",
            "platformVersion": "", "architecture": "x86", "model": "", "mobile": False, "bitness": "64", "wow64": False}}
    if variant == "phone":
        return {"userAgent": f"Mozilla/5.0 (Linux; Android 10; K) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/{major}.0.0.0 Mobile Safari/537.36",
                "platform": "Linux armv81", "userAgentMetadata": {
            "brands": brands, "fullVersionList": full_list, "fullVersion": full, "platform": "Android",
            "platformVersion": "16.0.0", "architecture": "", "model": "", "mobile": True, "bitness": "", "wow64": False}}
    if variant == "phone-wv":
        wv = [{"brand": "Not_A Brand", "version": "24"}, {"brand": "Chromium", "version": major},
              {"brand": "Android WebView", "version": major}]
        wv_full = [{"brand": "Not_A Brand", "version": "24.0.0.0"}, {"brand": "Chromium", "version": full},
                   {"brand": "Android WebView", "version": full}]
        return {"userAgent": f"Mozilla/5.0 (Linux; Android 10; K) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/{major}.0.0.0 Mobile Safari/537.36",
                "platform": "Linux armv81", "userAgentMetadata": {
            "brands": wv, "fullVersionList": wv_full, "fullVersion": full, "platform": "Android",
            "platformVersion": "16.0.0", "architecture": "", "model": "", "mobile": True, "bitness": "", "wow64": False}}
    if variant == "webview":
        return {"userAgent": default_ua} if default_ua and "wv)" in default_ua else None
    return None


def wear(page, variant, default_ua):
    """The identity of a variant on the page (app: the override of the one before taken off). False: none for it."""
    ua = page.value("navigator.userAgent") or ""
    override = identity(variant, ua, default_ua)
    if variant != "app" and override is None:
        print(f"[{variant}] skipped: no identity for it (engine UA {default_ua!r})")
        return False
    if override is None and page.overridden:
        page.call("Emulation.setUserAgentOverride", {"userAgent": ""})
        page.overridden = False
    if override:
        r = page.call("Emulation.setUserAgentOverride", override)
        if "error" in r:
            print(f"[{variant}] override refused: {r['error'].get('message')}")
        page.overridden = True
    return True


def attempt(page, out, url, variant, default_ua):
    page.events.clear()
    name, keep = variant.split("+")[0], variant.endswith("+keep")
    if keep:
        print(f"[{variant}] cookies of the attempt before kept")
    else:
        page.call("Network.clearBrowserCookies")
    if name in ("google", "facebook"):
        return social(page, out, url, name, default_ua)
    if not wear(page, name, default_ua):
        return
    page.call("Page.navigate", {"url": url})
    field = None
    for _ in range(40):
        page.pump(1)
        field = page.value(FIELD)
        if field:
            break
    finger = page.value(FINGER, wait=True)
    print(f"[{variant}] engine says: {finger}")
    for e in page.events:
        if e["method"] == "Network.requestWillBeSentExtraInfo":
            h = {k.lower(): v for k, v in e["params"].get("headers", {}).items()}
            if "sec-fetch-dest" in h and h.get("sec-fetch-dest") == "document":
                sent = {k: v for k, v in h.items() if k.startswith("sec-ch-") or k in ("user-agent", "x-requested-with")}
                print(f"[{variant}] page request headers: {json.dumps(sent)}")
                break
    if not field:
        print(f"[{variant}] result=no-field state={page.value(STATE)}")
        page.shot(f"{out}-{variant}.png")
        return
    f = json.loads(field)
    page.tap(*f["at"])
    time.sleep(0.4)
    page.call("Input.insertText", {"text": EMAIL})
    page.pump(1.5)
    before = page.value(STATE)
    button = page.value(BUTTON)
    print(f"[{variant}] field {f['id']}, before Continue: {before}")
    print(f"[{variant}] button: {button}")
    if not button:
        print(f"[{variant}] result=no-button")
        page.shot(f"{out}-{variant}.png")
        return
    b = json.loads(button)
    if b.get("covered"):
        page.value("(() => { const b = document.querySelector('button[data-testid=login-button]') || document.querySelector('button[type=submit]'); b && b.click(); })()")
    else:
        page.tap(*b["at"])
    state = None
    for _ in range(20):
        page.pump(1)
        state = json.loads(page.value(STATE) or "{}")
        if state.get("oops") or state.get("at") != json.loads(before).get("at") or \
                any(i.startswith(("password", "tel", "number")) or "one-time-code" in i for i in state.get("inputs", [])):
            break
    page.pump(3)
    state = json.loads(page.value(STATE) or "{}")
    result = "oops" if state.get("oops") else ("next-step" if state.get("at") != json.loads(before).get("at") or
                                               state.get("inputs") != json.loads(before).get("inputs") else "unchanged")
    print(f"[{variant}] result={result} at={state.get('at')} inputs={state.get('inputs')} text={state.get('text')!r}")
    urls, watched = {}, []
    for e in page.events:
        m, p = e["method"], e["params"]
        if m == "Network.requestWillBeSent":
            urls[p["requestId"]] = p["request"]["url"]
            if WATCHED.search(p["request"]["url"]):
                watched.append(short(p["request"]["url"]))
        elif m == "Network.responseReceived" and p["response"].get("status", 0) >= 400:
            print(f"[{variant}]   answer {p['response']['status']} {short(p['response']['url'])}")
        elif m == "Network.loadingFailed" and not p.get("canceled"):
            print(f"[{variant}]   failed {p.get('errorText')} {p.get('blockedReason') or ''} {short(urls.get(p['requestId']))}")
        elif m == "Runtime.exceptionThrown":
            d = p["exceptionDetails"]
            print(f"[{variant}]   exception {(d.get('exception', {}).get('description') or d.get('text', '')).splitlines()[0][:200]} ({short(d.get('url'))})")
        elif m == "Runtime.consoleAPICalled" and p.get("type") in ("error", "warning", "assert"):
            words = " ".join(str(a.get("value", a.get("description", "")))[:120] for a in p.get("args", [])[:3])
            print(f"[{variant}]   console.{p['type']} {words[:240]}")
        elif m == "Log.entryAdded" and p["entry"].get("level") in ("error", "warning"):
            print(f"[{variant}]   log.{p['entry']['level']} {p['entry'].get('text', '')[:200]} ({short(p['entry'].get('url'))})")
    if watched:
        print(f"[{variant}]   risk checks seen: {sorted(set(watched))[:12]}")
    page.shot(f"{out}-{variant}.png")


SOCIAL = r"""((name) => {
  const b = [...document.querySelectorAll('button, a')].filter(b => b.offsetParent !== null)
    .find(b => new RegExp('(continue|sign in|log in) with ' + name, 'i').test(b.innerText));
  if (!b) return null;
  b.scrollIntoView({ block: 'center' });
  const r = b.getBoundingClientRect();
  return JSON.stringify({ at: [r.left + r.width / 2, r.top + r.height / 2], text: b.innerText.trim().slice(0, 40) });
})"""

# The other site's first field and its button: Google's address and Next, Facebook's address.
OTHER_FIELD = r"""(() => {
  const f = document.querySelector('input[type=email], input#identifierId, input[name=email], input#m_login_email');
  if (!f || f.offsetParent === null) return null;
  f.scrollIntoView({ block: 'center' });
  const r = f.getBoundingClientRect();
  return JSON.stringify({ at: [r.left + r.width / 2, r.top + r.height / 2] });
})()"""

OTHER_NEXT = r"""(() => {
  const b = document.querySelector('#identifierNext button, #identifierNext') ||
    [...document.querySelectorAll('button, [role=button]')].filter(b => b.offsetParent !== null).find(b => /^(next|continue)$/i.test(b.innerText.trim()));
  if (!b) return null;
  b.scrollIntoView({ block: 'center' });
  const r = b.getBoundingClientRect();
  return JSON.stringify({ at: [r.left + r.width / 2, r.top + r.height / 2], text: b.innerText.trim().slice(0, 30) });
})()"""

# Words of a site that won't sign in an app's embedded page (Google: "This browser or app may not be
# secure", disallowed_useragent; Facebook: "embedded browser"), and of one that went on to look for
# the made-up address ("Couldn't find your Google Account").
REFUSED = re.compile(r"may not be secure|disallowed_useragent|isn.t supported|embedded browser|browser or app|"
                     r"access blocked|not compliant|unsupported browser", re.I)
WENT_ON = re.compile(r"couldn.t find your google account|enter a valid email|find your account|password", re.I)


def social(page, out, url, name, default_ua):
    """"Continue with <name>" pressed in the sign-in as the app is, then that site's first step."""
    tag = f"[{name}]"
    wear(page, "app", default_ua)
    page.call("Page.navigate", {"url": url})
    button = None
    for _ in range(40):
        page.pump(1)
        button = page.value(SOCIAL + f"({json.dumps(name)})")
        if button:
            break
    if not button:
        print(f"{tag} result=no-button state={page.value(STATE)}")
        page.shot(f"{out}-{name}.png")
        return
    page.tap(*json.loads(button)["at"])
    state = {}
    for _ in range(25):
        page.pump(1)
        state = json.loads(page.value(STATE) or "{}")
        if "spotify.com" not in state.get("at", "spotify.com") and (page.value(OTHER_FIELD) or REFUSED.search(state.get("text", ""))):
            break
    print(f"{tag} landed: at={state.get('at')} inputs={state.get('inputs')} text={state.get('text')!r}")
    for e in page.events:
        if e["method"] == "Network.requestWillBeSentExtraInfo":
            h = {k.lower(): v for k, v in e["params"].get("headers", {}).items()}
            if h.get("sec-fetch-dest") == "document" and ("google" in h.get(":authority", "") + h.get("host", "") or
                                                           "facebook" in h.get(":authority", "") + h.get("host", "")):
                sent = {k: v for k, v in h.items() if k.startswith("sec-ch-ua") or k in ("user-agent", "x-requested-with")}
                print(f"{tag} its page request headers: {json.dumps(sent)}")
                break
    if REFUSED.search(state.get("text", "")):
        print(f"{tag} result=refused-at-once")
        page.shot(f"{out}-{name}.png")
        return
    field = page.value(OTHER_FIELD)
    if not field:
        print(f"{tag} result=no-field")
        page.shot(f"{out}-{name}.png")
        return
    page.tap(*json.loads(field)["at"])
    time.sleep(0.4)
    page.call("Input.insertText", {"text": EMAIL})
    page.pump(1)
    nxt = page.value(OTHER_NEXT)
    print(f"{tag} next button: {nxt}")
    # Enter in the field, as the phone's keyboard's Go; then the button, tapped and clicked, if the page stays.
    page.call("Input.dispatchKeyEvent", {"type": "rawKeyDown", "key": "Enter", "code": "Enter", "windowsVirtualKeyCode": 13})
    page.call("Input.dispatchKeyEvent", {"type": "char", "key": "Enter", "text": "\r", "windowsVirtualKeyCode": 13})
    page.call("Input.dispatchKeyEvent", {"type": "keyUp", "key": "Enter", "code": "Enter", "windowsVirtualKeyCode": 13})
    for i in range(24):
        page.pump(1)
        state = json.loads(page.value(STATE) or "{}")
        if REFUSED.search(state.get("text", "")) or WENT_ON.search(state.get("text", "")):
            break
        if i == 5 and nxt:
            print(f"{tag} still there after Enter: the button tapped")
            page.tap(*json.loads(nxt)["at"])
        if i == 11:
            print(f"{tag} still there: the button clicked")
            page.value("(() => { const b = document.querySelector('#identifierNext button, #identifierNext'); b && b.click(); })()")
    text = state.get("text", "")
    result = "refused" if REFUSED.search(text) else ("went-on" if WENT_ON.search(text) else "unclear")
    print(f"{tag} result={result} at={state.get('at')} inputs={state.get('inputs')} text={text!r}")
    page.shot(f"{out}-{name}.png")


def main(base, out, url, variants):
    version = json.load(urllib.request.urlopen(base + "/json/version", timeout=20))
    print("web engine:", version.get("Browser"), "| default UA:", version.get("User-Agent"))
    pages = [p for p in json.load(urllib.request.urlopen(base + "/json", timeout=20)) if p.get("type") == "page"]
    host = urllib.parse.urlsplit(url).netloc
    target = next((p for p in pages if host in p.get("url", "")), None)
    if target is None:
        req = urllib.request.Request(base + "/json/new?about:blank", method="PUT")
        target = json.load(urllib.request.urlopen(req, timeout=20))
    page = Page(target["webSocketDebuggerUrl"])
    for domain in ("Page", "Network", "Runtime", "Log"):
        page.call(domain + ".enable")
    for v in variants:
        try:
            attempt(page, out, url, v, version.get("User-Agent"))
        except Exception as e:  # one variant failing mustn't lose the others
            print(f"[{v}] probe error: {type(e).__name__}: {e}")


if __name__ == "__main__":
    main(sys.argv[1], sys.argv[2], sys.argv[3], sys.argv[4:] or ["app"])
