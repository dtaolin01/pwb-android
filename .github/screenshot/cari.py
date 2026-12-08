"""Cari elemen di hasil 'uiautomator dump' berdasarkan teks → cetak titik tengahnya (x y)."""
import re, sys, xml.etree.ElementTree as ET
teks, berkas = sys.argv[1], sys.argv[2]
akar = ET.parse(berkas).getroot()
cocok = []
for n in akar.iter('node'):
    t = (n.get('text') or '') + '|' + (n.get('content-desc') or '')
    if teks.lower() in t.lower():
        x1, y1, x2, y2 = map(int, re.findall(r'\d+', n.get('bounds')))
        cocok.append(((x1 + x2) // 2, (y1 + y2) // 2, len(t)))
if not cocok:
    sys.exit(1)
x, y, _ = sorted(cocok, key=lambda c: c[2])[0]   # teks paling pas
print(x, y)
