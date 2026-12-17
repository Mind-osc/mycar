# The README's "Pour Binks a sake" card, with the QR code of myCar's Bitcoin address.
# Needs the qrcode package (pip install qrcode). Run: python3 docs/readme/make_binks.py docs/readme/pour-binks-a-sake.svg
# Check the code after any change: decoded, it must give bitcoin:<the address in capitals>.
import sys, random, qrcode
ADDR = "bc1qu8q2sc5kuccjj3zpzzfpj85xn7szp73nae9xlx"
qr = qrcode.QRCode(border=0, error_correction=qrcode.constants.ERROR_CORRECT_M)
qr.add_data("bitcoin:" + ADDR.upper())  # BIP 21; a bech32 address in capitals makes a smaller code (BIP 173)
qr.make(fit=True)
m = qr.get_matrix()
n = len(m)
QS = 168  # size of the code on the card
cell = QS / n
path = []
for y, row in enumerate(m):
    for x, v in enumerate(row):
        if v:
            path.append(f"M{x*cell:.2f},{y*cell:.2f}h{cell:.2f}v{cell:.2f}h-{cell:.2f}z")
W, H = 760, 232

# A sake bottle (tokkuri), drawn upright around its middle, then tipped to pour.
BOTTLE = ("M-9,-66 L9,-66 Q11,-61 6,-57 L6,-36 C6,-24 34,-14 34,12 C34,38 24,52 0,52 "
          "C-24,52 -34,38 -34,12 C-34,-14 -6,-24 -6,-36 L-6,-57 Q-11,-61 -9,-66 Z")
TILT = 104  # degrees: the mouth points right and a little down
# A skull for the label, upright around (0,0), about 22 units tall.
SKULL = ("M0,-11 C7,-11 11,-6 11,0 C11,4 9,6 7,7 L7,10 L-7,10 L-7,7 C-9,6 -11,4 -11,0 C-11,-6 -7,-11 0,-11 Z")
random.seed(7)
stars = "".join(
    f'<circle class="tw" cx="{random.uniform(150, 540):.0f}" cy="{random.uniform(14, 60):.0f}" r="{random.choice((1, 1.2, 1.5))}" '
    f'style="animation-delay:{random.uniform(0, 3):.2f}s"/>'
    for _ in range(14))
# Where the mouth ends up once the bottle is tipped, and the cup below it.
import math
a = math.radians(TILT)
BS = .8                     # the bottle's size on the card
BX, BY = 70, 84             # its middle, on the card's icon area
MX = BX + 66 * BS * math.sin(a)  # the mouth (0,-66) after the turn
MY = BY + 66 * BS * math.cos(a) * -1
CX, CY = MX + 2, 150        # the cup's rim, centred under the stream
drops = "".join(
    f'<ellipse class="dr" cx="{MX + 1:.1f}" cy="{MY + 6:.1f}" rx="2.6" ry="3.6" style="animation-delay:{d:.2f}s"/>'
    for d in (0, .35, .7, 1.05))
svg = f'''<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 {W} {H}" width="{W}" height="{H}" role="img" aria-label="Pour Binks a sake: send any amount of Bitcoin to {ADDR}">
<title>Pour Binks a sake, in Bitcoin</title>
<defs>
<linearGradient id="bg" x1="0" y1="0" x2="1" y2="1"><stop offset="0" stop-color="#1c0f2e"/><stop offset="1" stop-color="#0b1730"/></linearGradient>
<linearGradient id="gold" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="#ffe08a"/><stop offset="1" stop-color="#f5a524"/></linearGradient>
<linearGradient id="clay" x1="0" y1="0" x2="1" y2="0"><stop offset="0" stop-color="#fff6e6"/><stop offset="1" stop-color="#d9c7a6"/></linearGradient>
<linearGradient id="sake" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="#eaf3ff"/><stop offset="1" stop-color="#b9d3f5"/></linearGradient>
</defs>
<style>
text{{font-family:Inter,"Segoe UI",system-ui,-apple-system,Roboto,Helvetica,Arial,sans-serif}}
.tw{{fill:#fff;animation:tw 3s ease-in-out infinite;opacity:.15}}
@keyframes tw{{0%,100%{{opacity:.15}}50%{{opacity:.85}}}}
.dr{{fill:url(#sake);opacity:0;animation:dr 1.4s cubic-bezier(.55,0,1,.45) infinite}}
@keyframes dr{{0%{{transform:translateY(0);opacity:0}}12%{{opacity:.95}}88%{{opacity:.95}}100%{{transform:translateY({CY - MY - 8:.0f}px);opacity:0}}}}
.rp{{fill:none;stroke:#eaf3ff;stroke-width:1.6;opacity:0;transform-box:fill-box;transform-origin:center;animation:rp 1.4s ease-out infinite}}
@keyframes rp{{0%{{transform:scale(.3);opacity:.9}}100%{{transform:scale(1.25);opacity:0}}}}
@media (prefers-reduced-motion:reduce){{*{{animation:none!important}}.dr,.tw{{opacity:.6}}}}
</style>
<rect x="1" y="1" width="{W-2}" height="{H-2}" rx="28" fill="url(#bg)" stroke="url(#gold)" stroke-opacity=".7" stroke-width="2"/>
{stars}
<g transform="translate({BX},{BY}) rotate({TILT}) scale({BS})">
<path d="{BOTTLE}" fill="url(#clay)" stroke="url(#gold)" stroke-width="3"/>
<path d="M-6,-50 L6,-50" stroke="url(#gold)" stroke-width="4"/>
<circle cx="0" cy="14" r="20" fill="#0b1020" stroke="url(#gold)" stroke-width="2.5"/>
<g transform="translate(0,14) rotate(-90) scale(1.05)">
<path d="{SKULL}" fill="#f3ead8"/>
<circle cx="-4.2" cy="-1" r="2.9" fill="#0b1020"/><circle cx="4.2" cy="-1" r="2.9" fill="#0b1020"/>
<path d="M0,3 l-1.6,2.6 h3.2z" fill="#0b1020"/>
<path d="M-3.5,10 v-2.6 M0,10 v-2.6 M3.5,10 v-2.6" stroke="#0b1020" stroke-width="1.2"/>
</g>
</g>
{drops}
<g transform="translate({CX:.1f},{CY})">
<ellipse class="rp" cx="0" cy="0" rx="14" ry="3.2" style="animation-delay:.2s"/>
<path d="M-22,0 L22,0 L17,24 Q16,28 12,28 L-12,28 Q-16,28 -17,24 Z" fill="url(#gold)"/>
<ellipse cx="0" cy="0" rx="22" ry="5" fill="#f5a524"/>
<ellipse cx="0" cy="0.6" rx="18" ry="3.6" fill="url(#sake)"/>
<ellipse class="rp" cx="0" cy="0.6" rx="12" ry="2.6"/>
<rect x="-10" y="28" width="20" height="5" rx="2" fill="#d48a12"/>
</g>
<text x="176" y="98" font-size="38" font-weight="800" fill="#ffffff" letter-spacing="-.5">Pour Binks a sake</text>
<text x="178" y="132" font-size="19" font-weight="600" fill="url(#gold)">in Bitcoin, any amount</text>
<text x="178" y="172" font-size="14.5" font-weight="500" fill="#c9d2e3" font-family="ui-monospace,SFMono-Regular,Menlo,Consolas,monospace">{ADDR}</text>
<text x="178" y="198" font-size="13" fill="#8d97ab">No ads, no tracking: Binks' sake keeps myCar sailing.</text>
<g transform="translate({W-QS-32},{(H-QS)//2})">
<rect x="-10" y="-10" width="{QS+20}" height="{QS+20}" rx="14" fill="#fff"/>
<path d="{''.join(path)}" fill="#0b1020"/>
</g>
</svg>'''
open(sys.argv[1], "w").write(svg)
print("modules", n, "mouth", round(MX), round(MY))
