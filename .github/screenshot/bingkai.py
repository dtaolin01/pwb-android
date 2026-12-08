"""Bingkai screenshot HP (1080x2400) jadi gambar Play Store 1080x1920 (rasio 9:16) dengan judul."""
import glob, os, sys
from PIL import Image, ImageDraw, ImageFilter, ImageFont

MASUK, KELUAR = sys.argv[1], sys.argv[2]
os.makedirs(KELUAR, exist_ok=True)

JUDUL = {
    'supir-1-beranda':     'Pesanan & rute\ndalam satu layar',
    'supir-2-peta':        'Posisi truk & rute\nmenuju tujuan',
    'supir-3-foto-bukti':  'Foto bukti dengan\ntanggal, jam & alamat',
    'supir-3b-bawah':      'Selesaikan pesanan\nsetelah barang diterima',
    'supir-4-login':       'Masuk cukup dengan\nnomor HP & plat truk',
    'admin-1-beranda':     'Ringkasan operasional\nsetiap hari',
    'admin-2-armada':      'Peta armada\nrealtime',
    'admin-3-pengiriman':  'Semua pengiriman\nterpantau',
    'admin-4-detail':      'Status, foto bukti &\ntanda tangan penerima',
    'checker-1-beranda':   'Truk yang akan\nmemuat hari ini',
    'checker-2-muatan':    'Rincian muatan\nsetiap truk',
    'checker-3-notifikasi':'Kabar truk masuk\ndan keluar pabrik',
    'checker-4-login':     'Masuk dengan\nnomor HP & PIN',
}

def font(nama, ukuran):
    for f in [f'/usr/share/fonts/opentype/inter/{nama}.otf', '/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf']:
        if os.path.exists(f):
            return ImageFont.truetype(f, ukuran)
    return ImageFont.load_default()

F_JUDUL = font('InterDisplay-Bold', 68)
W, H = 1080, 1920

def latar():
    g = Image.new('RGB', (W, H))
    d = ImageDraw.Draw(g)
    a, b = (9, 30, 78), (20, 83, 174)
    for y in range(H):
        t = y / H
        d.line([(0, y), (W, y)], fill=tuple(int(a[i] + (b[i] - a[i]) * t) for i in range(3)))
    # lengkung khas logo PWB
    d.arc([-300, 1350, W + 300, 2600], 200, 340, fill=(255, 255, 255), width=3)
    return g

for f in sorted(glob.glob(os.path.join(MASUK, '*.png'))):
    kode = os.path.splitext(os.path.basename(f))[0]
    hp = Image.open(f).convert('RGB')
    # buang status bar emulator (jam/ikon sistem) supaya semua gambar seragam
    hp = hp.crop((0, int(hp.height * 0.047), hp.width, hp.height))
    tinggi = 1500
    lebar = int(hp.width * tinggi / hp.height)
    hp = hp.resize((lebar, tinggi), Image.LANCZOS)

    g = latar().convert('RGBA')
    x, y = (W - lebar) // 2, 360
    # bayangan
    bay = Image.new('RGBA', (W, H), (0, 0, 0, 0))
    ImageDraw.Draw(bay).rounded_rectangle([x, y + 18, x + lebar, y + tinggi + 18], 52, fill=(0, 0, 0, 120))
    g.alpha_composite(bay.filter(ImageFilter.GaussianBlur(28)))
    # bingkai HP
    ImageDraw.Draw(g).rounded_rectangle([x - 14, y - 14, x + lebar + 14, y + tinggi + 14], 60, fill=(15, 20, 35))
    topeng = Image.new('L', hp.size, 0)
    ImageDraw.Draw(topeng).rounded_rectangle([0, 0, lebar, tinggi], 46, fill=255)
    g.paste(hp, (x, y), topeng)

    d = ImageDraw.Draw(g)
    d.rectangle([W // 2 - 36, 92, W // 2 + 36, 98], fill=(211, 42, 38))
    d.multiline_text((W // 2, 120), JUDUL.get(kode, ''), font=F_JUDUL, fill='white', anchor='ma', align='center', spacing=10)
    g.convert('RGB').save(os.path.join(KELUAR, kode + '.png'))
    print('✓', kode)
