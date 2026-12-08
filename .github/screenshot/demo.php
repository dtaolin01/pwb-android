<?php
/**
 * Data CONTOH untuk screenshot Play Store — dijalankan di salinan website sementara di
 * GitHub Actions (database SQLite baru), TIDAK menyentuh data PWB yang asli.
 *   php demo.php /path/ke/ptpwb
 * Menulis token login aplikasi ke stdout (JSON) untuk dipakai jalan.sh.
 */
$root = $argv[1];
require "$root/vendor/autoload.php";
$app = require "$root/bootstrap/app.php";
$app->make(Illuminate\Contracts\Console\Kernel::class)->bootstrap();

use App\Models\{AdminNotifikasi, Checker, LokasiTruk, Pelanggan, Pengaturan, Pengiriman, Supir, Truck, User};
use App\Support\FotoBukti;
use Illuminate\Http\UploadedFile;
use Illuminate\Support\Facades\Hash;

foreach (['pabrik_nama' => 'Pabrik Semen Palaran', 'pabrik_alamat' => 'Palaran, Samarinda', 'pabrik_lat' => -0.5990, 'pabrik_lng' => 117.2000,
          'radius_pabrik' => 300, 'radius_tujuan' => 300, 'jarak_dekat' => 5] as $k => $v) {
    Pengaturan::simpan($k, $v);
}

$pelanggan = [];
foreach ([['PT Maju Jaya Konstruksi', 'Balikpapan', -1.2379, 116.8529], ['CV Bumi Bangun', 'Tenggarong', -0.4167, 116.9833], ['PT Prima Beton', 'Bontang', 0.1333, 117.5000]] as [$n, $k, $la, $ln]) {
    $pelanggan[] = Pelanggan::create(['nama' => $n, 'kontak' => 'Bapak Andi', 'email' => 'pelanggan'.count($pelanggan).'@contoh.id', 'telepon' => '08120000009'.count($pelanggan),
        'alamat' => "Jl. Contoh Industri No. 5, $k", 'lat' => $la, 'lng' => $ln, 'kota' => $k, 'lokasi_sumber' => 'otomatis']);
}

$barang = [
    [['nama' => 'Semen Conch 50kg', 'kode' => 'SC-50', 'qty' => 400, 'satuan' => 'sak']],
    [['nama' => 'Semen Conch 50kg', 'kode' => 'SC-50', 'qty' => 300, 'satuan' => 'sak'], ['nama' => 'Semen Conch 40kg', 'kode' => 'SC-40', 'qty' => 150, 'satuan' => 'sak']],
    [['nama' => 'Semen Conch 50kg', 'kode' => 'SC-50', 'qty' => 500, 'satuan' => 'sak']],
    [['nama' => 'Semen Conch 40kg', 'kode' => 'SC-40', 'qty' => 600, 'satuan' => 'sak']],
    [],
    [['nama' => 'Semen Conch 50kg', 'kode' => 'SC-50', 'qty' => 350, 'satuan' => 'sak']],
];
$nama   = ['Budi Santoso', 'Ahmad Fauzi', 'Dedi Kurniawan', 'Agus Pratama', 'Rizky Maulana', 'Hendra Saputra'];
$plat   = ['KT 1234 AB', 'KT 5678 CD', 'KT 9012 EF', 'KT 3456 GH', 'KT 7890 IJ', 'KT 2468 KL'];
$pos    = [[-0.6000, 117.2002], [-0.5650, 117.1800], [-0.9956, 116.9782], [-1.2300, 116.8600], [-0.5525, 117.1539], [-0.7500, 117.1000]];
$status = ['muat', 'menuju_pabrik', 'dalam_perjalanan', 'tiba', null, 'dalam_perjalanan'];

$utama = null;
foreach ($nama as $i => $n) {
    $s = Supir::create(['nama' => $n, 'telepon' => '0812000000'.$i]);
    $t = Truck::create(['plat' => $plat[$i], 'jenis' => $i % 2 ? 'Fuso' : 'Tronton', 'kapasitas_ton' => $i % 2 ? 15 : 25,
        'supir_id' => $s->id, 'status' => $status[$i] ? 'digunakan' : 'tersedia']);
    $w = now()->subMinutes(1 + $i);
    if ($status[$i]) {
        $c = $i === 2 ? $pelanggan[0] : $pelanggan[$i % 3];   // Dedi: Samarinda → Balikpapan (lewat SPBU KM 36)
        $p = Pengiriman::create(['no_resi' => 'PWB-'.now()->format('Ymd').'-000'.($i + 1), 'pelanggan_id' => $c->id, 'truck_id' => $t->id,
            'asal' => 'Samarinda', 'asal_lat' => -0.5990, 'asal_lng' => 117.2000,
            'tujuan' => $c->kota, 'tujuan_lat' => $c->lat, 'tujuan_lng' => $c->lng,
            'penjual' => 'PT Conch Kaltim', 'barang' => $barang[$i], 'muatan' => 'Semen Conch',
            'tanggal_kirim' => today(), 'estimasi_tiba' => today()->addDay(),
            'status' => $status[$i], 'posisi_lat' => $pos[$i][0], 'posisi_lng' => $pos[$i][1], 'posisi_update' => $w]);
        foreach (Pengiriman::LANGKAH_STANDAR as $u => $j) {
            $p->events()->create(['urutan' => $u + 1, 'judul' => $j, 'waktu' => $u < 3 ? now()->subHours(4 - $u) : null,
                'lokasi' => $u < 3 ? 'Samarinda' : null, 'selesai' => $u < 3]);
        }
        if ($i === 2) {
            $utama = [$s, $t, $p];
        }
    }
    // jejak beberapa titik supaya rute terlihat
    for ($k = 6; $k >= 0; $k--) {
        LokasiTruk::create(['truck_id' => $t->id, 'lat' => $pos[$i][0] + $k * 0.004, 'lng' => $pos[$i][1] + $k * 0.003,
            'waktu' => $w->copy()->subMinutes($k * 3), 'akurasi' => 8]);
    }
}

// Foto bukti contoh untuk pengiriman utama (dari foto armada PWB di website)
[$s, $t, $p] = $utama;
$sumber = "$root/public/images/pwb-contact-bg.jpg";
foreach ([0, 1] as $k) {
    $tmp = tempnam(sys_get_temp_dir(), 'bukti').'.jpg';
    copy($sumber, $tmp);
    FotoBukti::simpan($p, new UploadedFile($tmp, "bukti$k.jpg", 'image/jpeg', null, true), -0.9956, 116.9782, now()->subMinutes(5 - $k));
}

$admin = User::forceCreate(['username' => 'admin', 'email' => 'admin@contoh.id', 'password' => Hash::make('rahasia123'), 'disetujui' => true]);
foreach ([['pabrik', 'KT 5678 CD masuk area pabrik', 'Siap muat 450 sak Semen Conch.'], ['status', 'KT 9012 EF dalam perjalanan', 'Menuju PT Maju Jaya Konstruksi, Balikpapan.']] as [$j, $ju, $is]) {
    rescue(fn () => AdminNotifikasi::create(['jenis' => $j, 'judul' => $ju, 'isi' => $is]), report: false);
}
// Notifikasi pabrik untuk aplikasi Checker
foreach ([['mendekati', 1, 'KT 5678 CD mendekati pabrik', 'Ahmad Fauzi · ±2,1 km lagi · 300 sak Semen Conch 50kg, 150 sak Semen Conch 40kg', 2100, 3],
          ['masuk', 0, 'KT 1234 AB masuk area pabrik', 'Budi Santoso · siap muat 400 sak Semen Conch 50kg', null, 7],
          ['keluar', 3, 'KT 3456 GH keluar pabrik', 'Agus Pratama · menuju PT Maju Jaya Konstruksi, Balikpapan', null, 26]] as [$jn, $ti, $ju, $ps, $jr, $mnt]) {
    $tr = Truck::orderBy('id')->skip($ti)->first();
    rescue(fn () => App\Models\NotifikasiPabrik::create(['jenis' => $jn, 'truck_id' => $tr->id, 'pengiriman_id' => $tr->pengiriman()->latest('id')->value('id'),
        'plat' => $tr->plat, 'nama_supir' => $tr->supir?->nama, 'judul' => $ju, 'pesan' => $ps, 'jarak_m' => $jr, 'waktu' => now()->subMinutes($mnt)]), report: false);
}
Checker::create(['nama' => 'Pak Rahmat', 'telepon' => '081311112222', 'pin' => '123456']);

echo json_encode(['supir_telepon' => $s->telepon, 'supir_plat' => $t->plat]), "\n";
