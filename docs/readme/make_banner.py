# The README's animated banner, in the style of Roger's welcome in the car: the bubbles leave the dock
# and fan out, the ship sails, a gold course leads to a star, the motto word by word.
# Run: python3 docs/readme/make_banner.py docs/readme/roger-banner.svg
import math, random, sys
random.seed(8)
W, H = 1280, 420
SEA = 304
out = []
a = out.append
a(f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 {W} {H}" width="{W}" height="{H}" role="img" aria-label="myCar 0.8: bubbles leave the dock and fan out, a pirate ship sails, a gold course leads to a star. You choose it all: your car is your course.">')
a('<title>myCar 0.8 - You choose it all: your car is your course.</title>')
a('''<defs>
<linearGradient id="sky" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="#02050f"/><stop offset=".55" stop-color="#071431"/><stop offset="1" stop-color="#0d2650"/></linearGradient>
<linearGradient id="sea1" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="#0f2e57"/><stop offset="1" stop-color="#081a35"/></linearGradient>
<linearGradient id="sea2" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="#123a6b"/><stop offset="1" stop-color="#06142b"/></linearGradient>
<linearGradient id="sea3" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="#0b2448"/><stop offset="1" stop-color="#030a18"/></linearGradient>
<linearGradient id="gold" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="#ffe08a"/><stop offset="1" stop-color="#f5a524"/></linearGradient>
<linearGradient id="sunset" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="#ff5f6d"/><stop offset="1" stop-color="#ffc371"/></linearGradient>
<linearGradient id="glassG" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="#ffffff" stop-opacity=".38"/><stop offset=".55" stop-color="#ffffff" stop-opacity="0"/></linearGradient>
<radialGradient id="moonGlow"><stop offset="0" stop-color="#fff3c4" stop-opacity=".55"/><stop offset="1" stop-color="#fff3c4" stop-opacity="0"/></radialGradient>
<radialGradient id="starGlow"><stop offset="0" stop-color="#ffd76a" stop-opacity=".9"/><stop offset="1" stop-color="#ffd76a" stop-opacity="0"/></radialGradient>
</defs>''')
css = []
c = css.append
c('''text{font-family:Inter,"Segoe UI",system-ui,-apple-system,Roboto,Helvetica,Arial,sans-serif}
.tw{animation:tw 3.2s ease-in-out infinite}
@keyframes tw{0%,100%{opacity:.25}50%{opacity:1}}
.w1{animation:wv 7s linear infinite}.w2{animation:wv 5s linear infinite}.w3{animation:wv 3.6s linear infinite}
@keyframes wv{to{transform:translateX(-160px)}}
.bob{animation:bob 4.4s ease-in-out infinite}
@keyframes bob{0%,100%{transform:translateY(0) rotate(-2.6deg)}50%{transform:translateY(-6px) rotate(2.6deg)}}
.flag{transform-origin:0 0;animation:flag 1.1s ease-in-out infinite alternate}
@keyframes flag{from{transform:skewY(-6deg) scaleX(1)}to{transform:skewY(5deg) scaleX(.9)}}
.fl{animation:fl 4s ease-in-out infinite}
@keyframes fl{0%,100%{transform:translateY(0)}50%{transform:translateY(-5px)}}
.fade{animation:fade .7s ease-out both}
@keyframes fade{from{opacity:0;transform:translateY(10px)}to{opacity:1;transform:none}}
.dot{animation:dot .25s ease-out both}
@keyframes dot{from{opacity:0}to{opacity:1}}
.star{animation:starIn .6s cubic-bezier(.3,1.6,.5,1) both,pulse 2.4s ease-in-out 6.2s infinite}
@keyframes starIn{from{transform:scale(0) rotate(-90deg)}to{transform:none}}
@keyframes pulse{0%,100%{transform:scale(1)}50%{transform:scale(1.18)}}
.glow{animation:glow 2.4s ease-in-out 6.2s infinite,dot .6s ease-out both}
@keyframes glow{0%,100%{opacity:.55}50%{opacity:1}}
@media (prefers-reduced-motion:reduce){*{animation:none!important}}''')
a(f'<rect width="{W}" height="{H}" fill="url(#sky)"/>')
# stars
for i in range(70):
    x, y = random.uniform(10, W-10), random.uniform(8, SEA-70)
    r = random.choice([.8, 1, 1.2, 1.5, 1.9])
    d = random.uniform(0, 3.2)
    a(f'<circle class="tw" cx="{x:.0f}" cy="{y:.0f}" r="{r}" fill="#fff" style="animation-delay:-{d:.2f}s"/>')
# moon
a('<circle cx="1206" cy="66" r="70" fill="url(#moonGlow)"/><circle cx="1206" cy="66" r="24" fill="#fff6dc"/><circle cx="1215" cy="60" r="21" fill="#071431" opacity=".9"/>')
def wave(y, amp, cls, fill, phase=0):
    p = [f'M-160,{H}', f'L-160,{y}']
    x = -160
    while x < W + 320:
        p.append(f'q40,{-amp} 80,0 q40,{amp} 80,0')
        x += 160
    p.append(f'L{x},{H} Z')
    return f'<g class="{cls}"><path d="{" ".join(p)}" fill="{fill}" transform="translate({phase},0)"/></g>'
a(wave(SEA - 8, 7, 'w1', 'url(#sea1)'))
# ship
ship = '''<g transform="translate(205,%d)"><g class="bob">
<path d="M-112,-12 L104,-12 Q98,14 70,24 L-82,24 Q-106,12 -112,-12 Z" fill="#3a2414"/>
<path d="M-112,-12 L-112,-40 L-76,-40 L-66,-12 Z" fill="#4a2e18"/>
<path d="M-110,-2 L100,-2" stroke="#e8b54a" stroke-width="3"/>
<g fill="#ffd27a"><rect x="-60" y="4" width="9" height="7" rx="1.5"/><rect x="-32" y="4" width="9" height="7" rx="1.5"/><rect x="-4" y="4" width="9" height="7" rx="1.5"/><rect x="24" y="4" width="9" height="7" rx="1.5"/><rect x="52" y="4" width="9" height="7" rx="1.5"/><rect x="-104" y="-33" width="8" height="8" rx="1.5"/><rect x="-90" y="-33" width="8" height="8" rx="1.5"/></g>
<path d="M104,-12 L152,-44" stroke="#4a2e18" stroke-width="4" stroke-linecap="round"/>
<g stroke="#4a2e18" stroke-width="5" stroke-linecap="round"><path d="M-54,-12 V-118"/><path d="M8,-12 V-160"/><path d="M62,-12 V-118"/></g>
<g fill="#f2e6cc" stroke="#cdbb95" stroke-width="1.2">
<path d="M-82,-110 Q-54,-100 -26,-110 L-30,-74 Q-54,-64 -78,-74 Z"/><path d="M-84,-68 Q-54,-56 -24,-68 L-28,-30 Q-54,-20 -80,-30 Z"/>
<path d="M-26,-150 Q8,-138 42,-150 L38,-108 Q8,-96 -22,-108 Z"/><path d="M-30,-102 Q8,-88 46,-102 L42,-44 Q8,-30 -26,-44 Z"/>
<path d="M36,-110 Q62,-100 88,-110 L84,-76 Q62,-66 40,-76 Z"/><path d="M34,-70 Q62,-58 90,-70 L86,-34 Q62,-24 38,-34 Z"/>
<path d="M68,-112 L148,-42 L72,-30 Z"/></g>
<path d="M-6,-128 l9,5 l-9,5 m14,-10 l0,10" stroke="#3a2414" stroke-width="0" fill="none"/>
<g stroke="#2a1a0e" stroke-width=".8" opacity=".6"><path d="M8,-160 L152,-44"/><path d="M8,-160 L-112,-40"/><path d="M-54,-118 L-112,-40"/></g>
<g transform="translate(8,-160)"><g class="flag"><path d="M0,0 h40 q-4,12 0,26 h-40 Z" fill="#0b0b0e"/>
<circle cx="19" cy="10" r="5.4" fill="#f4f1ea"/><rect x="15.5" y="13.5" width="7" height="4" rx="1" fill="#f4f1ea"/>
<circle cx="17" cy="9.6" r="1.4" fill="#0b0b0e"/><circle cx="21" cy="9.6" r="1.4" fill="#0b0b0e"/>
<path d="M10,19 L28,25 M28,19 L10,25" stroke="#f4f1ea" stroke-width="2" stroke-linecap="round"/></g></g>
</g></g>''' % (SEA + 2)
a(ship)
a(wave(SEA + 14, 6, 'w2', 'url(#sea2)', -40))
a(wave(SEA + 40, 5, 'w3', 'url(#sea3)', -90))
# the gold course: dots on a curve from the bow to a star
P0, P1, P2 = (372, SEA + 16), (720, SEA + 70), (1124, SEA + 22)
def bez(t):
    return ((1-t)**2*P0[0] + 2*(1-t)*t*P1[0] + t*t*P2[0], (1-t)**2*P0[1] + 2*(1-t)*t*P1[1] + t*t*P2[1])
N = 46
for i in range(N):
    x, y = bez(i / (N - 1))
    a(f'<circle class="dot" cx="{x:.1f}" cy="{y:.1f}" r="{2.6 + 0.6*math.sin(i):.1f}" fill="url(#gold)" style="animation-delay:{2.6 + i*0.06:.2f}s"/>')
sx, sy = P2[0] + 30, P2[1] - 6
a(f'<circle class="glow" cx="{sx}" cy="{sy}" r="34" fill="url(#starGlow)" style="animation-delay:5.4s,5.4s"/>')
pts = []
for k in range(10):
    ang = -math.pi/2 + k*math.pi/5
    rr = 17 if k % 2 == 0 else 7
    pts.append(f'{rr*math.cos(ang):.1f},{rr*math.sin(ang):.1f}')
a(f'<g transform="translate({sx},{sy})"><path class="star" style="animation-delay:5.4s,6.2s" d="M{" L".join(pts)} Z" fill="url(#gold)"/></g>')
# bubbles: from a bar down the left, through a fan, to where the driver put them
glyph = {
 'clock': '<circle r="11" fill="none" stroke="#fff" stroke-width="2.4"/><path d="M0,-6 V0 L5,3" stroke="#fff" stroke-width="2.4" fill="none" stroke-linecap="round"/>',
 'map': '<path d="M0,-12 L9,10 L0,5 L-9,10 Z" fill="#fff"/>',
 'song': '<path d="M-3,8 a5,4 0 1,1 0,-.1 Z M2,7 V-10 l8,3 v5 l-8,-3" fill="#fff" stroke="#fff" stroke-width="1.6" stroke-linejoin="round"/>',
 'games': '<rect x="-12" y="-7" width="24" height="14" rx="7" fill="#fff"/><path d="M-6,-3 v6 M-9,0 h6" stroke="#14b8a6" stroke-width="2.2" stroke-linecap="round"/><circle cx="5" cy="-2" r="1.8" fill="#14b8a6"/><circle cx="8" cy="2" r="1.8" fill="#14b8a6"/>',
 'jolly': '<path d="M0,-13 Q2,-2 13,0 Q2,2 0,13 Q-2,2 -13,0 Q-2,-2 0,-13 Z" fill="#fff"/><circle cx="9" cy="-9" r="2" fill="#fff"/>',
 'mic': '<rect x="-5" y="-12" width="10" height="16" rx="5" fill="#fff"/><path d="M-9,0 a9,9 0 0,0 18,0 M0,9 v5" stroke="#fff" stroke-width="2.4" fill="none" stroke-linecap="round"/>',
 'grid': '<g fill="#fff"><rect x="-10" y="-10" width="8" height="8" rx="2"/><rect x="2" y="-10" width="8" height="8" rx="2"/><rect x="-10" y="2" width="8" height="8" rx="2"/><rect x="2" y="2" width="8" height="8" rx="2"/></g>',
}
fills = {'clock': '#1b2333', 'map': '#2b6be6', 'song': 'url(#sunset)', 'games': '#14b8a6', 'jolly': '#8b5cf6', 'mic': '#1b2333', 'grid': '#1b2333'}
order = ['clock', 'map', 'song', 'games', 'jolly', 'mic', 'grid']
bar = [(40, 46 + i*50) for i in range(7)]
final = {'clock': (958, 64), 'map': (1046, 132), 'song': (1132, 96), 'games': (1004, 206), 'jolly': (1100, 190), 'mic': (60, 64), 'grid': (126, 46)}
cx, cy, rx, ry = 640, 190, 360, 130
R = 25
for i, name in enumerate(order):
    fx, fy = final[name]
    bx, by = bar[i]
    ang = math.radians(200 + i * (140 / 6))
    px, py = cx + rx*math.cos(ang), cy + ry*math.sin(ang)
    d0 = (bx - fx, by - fy); d1 = (px - fx, py - fy)
    kf = f'b{i}'
    c(f'@keyframes {kf}{{0%{{transform:translate({d0[0]:.0f}px,{d0[1]:.0f}px) scale(.8);opacity:0}}12%{{transform:translate({d0[0]:.0f}px,{d0[1]:.0f}px) scale(1);opacity:1}}55%{{transform:translate({d1[0]:.0f}px,{d1[1]:.0f}px) scale(1.12)}}100%{{transform:none}}}}')
    c(f'.{kf}{{animation:{kf} 2.8s cubic-bezier(.45,0,.25,1) {0.1 + i*0.08:.2f}s both}}')
    a(f'<g transform="translate({fx},{fy})"><g class="{kf}"><g class="fl" style="animation-delay:-{i*0.6:.1f}s">'
      f'<circle r="{R}" cy="3" fill="#000" opacity=".35"/><circle r="{R}" fill="{fills[name]}"/>'
      f'<circle r="{R}" fill="url(#glassG)"/><circle r="{R-0.7}" fill="none" stroke="#fff" stroke-opacity=".28" stroke-width="1.4"/>'
      f'{glyph[name]}</g></g></g>')
# words
a(f'<text class="fade" x="{W//2}" y="128" text-anchor="middle" font-size="92" font-weight="800" fill="#fff" letter-spacing="-2" style="animation-delay:2.7s">myCar</text>')
a(f'<g class="fade" style="animation-delay:3.0s"><rect x="{W//2-58}" y="146" width="116" height="30" rx="15" fill="#ffffff" fill-opacity=".1" stroke="url(#gold)" stroke-width="1.5"/>'
  f'<text x="{W//2}" y="167" text-anchor="middle" font-size="16" font-weight="700" fill="url(#gold)" letter-spacing="1.5">0.8 · ROGER</text></g>')
top = ['You', 'choose', 'it', 'all:']
bottom = ['your', 'car', 'is', 'your', 'course.']
def line(words, y, size, fill, weight, start):
    s = f'<text x="{W//2}" y="{y}" text-anchor="middle" font-size="{size}" font-weight="{weight}" fill="{fill}">'
    for k, w in enumerate(words):
        s += f'<tspan class="dot" style="animation-delay:{start + k*0.2:.2f}s">{w}{" " if k < len(words)-1 else ""}</tspan>'
    return s + '</text>'
a(line(top, 218, 30, '#e8ecf5', 600, 3.4))
a(line(bottom, 258, 36, 'url(#gold)', 800, 4.2))
a('<style>' + '\n'.join(css) + '</style>')
a('</svg>')
open(sys.argv[1], 'w').write('\n'.join(out))
