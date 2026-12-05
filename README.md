# PetCare 🐾

PetCare, evcil hayvan sahiplerinin hayvanlarının sağlık bilgilerini, aşılarını, veteriner randevularını ve bakım süreçlerini tek bir platform üzerinden yönetmelerini amaçlayan bir web uygulamasıdır.

Proje, kullanıcı dostu bir arayüz ve güvenli bir altyapı hedeflenerek geliştirilmektedir.

## Özellikler

### Tamamlanan Özellikler

- Kullanıcı kaydı, girişi ve çıkışı
- Oturum yönetimi
- Şifrelerin PBKDF2 algoritmasıyla hashlenmesi
- Form doğrulamaları ve e-posta benzersizlik kontrolü
- Başarısız giriş denemelerinin sınırlandırılması (Rate Limiting)
- Validasyon hatalarında ilgili alan adlarının gösterilmesi
- Evcil hayvan profili yönetimi
- Sağlık kayıtları yönetimi
- Aşı takibi ve veteriner değerlendirmeleri
- Veteriner randevusu oluşturma ve iptal etme
- Veteriner kliniklerinin listelenmesi, aranması ve ilçe bazında filtrelenmesi
- Klinik detayları, Google Maps konum araması ve yol tarifi bağlantıları
- Pet Sitter
- Manuel ve otomatik hatırlatıcı yönetimi
- Kategori bazlı filtreleme ve interaktif hatırlatıcı takvimi
- Veteriner randevuları ve Pet Sitter taleplerinin ortak rezervasyon sayfasında görüntülenmesi
- Kullanıcı profili görüntüleme ve düzenleme
- Profil fotoğrafı yükleme, değiştirme ve kaldırma
- Ortak üst menüde dinamik profil fotoğrafı gösterimi
- Kategori bazlı bildirim tercihlerinin yönetilmesi
- Gerçek hatırlatıcı, randevu ve aşı verileriyle dinamik bildirim paneli
- Güvenli şifre ve e-posta değiştirme
- Hesap silme
- Ortak toast bildirimleri ve onay pencereleri

## Kullanılan Teknolojiler

| Alan | Teknolojiler |
|---|---|
| Backend | Java 21, Jakarta EE 10 |
| Frontend | HTML, CSS, JavaScript |
| Veritabanı | PostgreSQL 16 |
| ORM | JPA (EclipseLink) |
| Sunucu | Payara Server 6 |
| Test | JUnit 5, Mockito |
| Diğer | Maven, Git, GitHub |

## Proje Mimarisi

PetCare, katmanlı mimari kullanılarak geliştirilmektedir.

```text
src/main/java/com/petcare/
│
├── config/         → REST API yapılandırması
├── controller/     → REST API işlemleri
├── dto/            → API veri aktarım modelleri
├── entity/         → Veri modelleri
├── exception/      → Hata yönetimi
├── repository/     → Veritabanı işlemleri
└── service/        → İş mantığı ve güvenlik
```

Katmanların sorumlulukları:

- **Controller:** HTTP isteklerini karşılar ve API yanıtlarını oluşturur.
- **DTO:** API üzerinden taşınan verilerin yapısını tanımlar.
- **Service:** İş kurallarını ve kimlik doğrulama işlemlerini yönetir.
- **Repository:** Veritabanı işlemlerini gerçekleştirir.
- **Entity:** Veritabanında saklanan veri modellerini temsil eder.
- **Exception:** Validasyon hatalarını uygun HTTP yanıtlarına dönüştürür.
- **Config:** REST API yapılandırmasını içerir.

## Kurulum

### 1. Projeyi Klonlayın

```bash
git clone https://github.com/software-lecture-labs/pet-care.git
cd pet-care
```

### 2. Veritabanını Oluşturun

PostgreSQL üzerinde `petcare_db` veritabanını oluşturun.

pgAdmin üzerinden oluşturduğunuz veritabanına bağlanarak
aşağıdaki SQL dosyalarını belirtilen sırayla çalıştırın:

| Sıra | SQL Dosyası | Açıklama |
|---|---|---|
| 1 | `schema.sql` | Kullanıcı ve hayvan tablolarını oluşturur. |
| 2 | `appointments_schema.sql` | Veteriner, müsait saat ve randevu tablolarını oluşturur. |
| 3 | `health_records_schema.sql` | Sağlık kayıtları tablosunu oluşturur. |
| 4 | `health_records_vaccine_details.sql` | Aşı türü ve ürün bilgilerini ekler. |
| 5 | `health_records_vaccine_dose.sql` | Aşı doz bilgisini ekler. |
| 6 | `vaccinations_schema.sql` | Aşı takibi tablosunu oluşturur. |
| 7 | `vaccinations_health_record_link.sql` | Aşı ve sağlık kayıtları arasındaki ilişkiyi oluşturur. |
| 8 | `clinics_schema.sql` | Klinik tablosunu ve veteriner-klinik ilişkisini oluşturur. |
| 9 | `appointments_clinic_migration.sql` | Klinik bazlı randevu altyapısını oluşturur. |
| 10 | `appointments_seed.sql` | Örnek veterinerleri ve müsait saatleri ekler. |
| 11 | `clinics_real_seed.sql` | Veteriner klinik kayıtlarını ekler. |
| 12 (isteğe bağlı) | `clinics_seed.sql` | Demo klinik kaydını ekler. |
| 13 | `pet_sitters_schema.sql` | Bakıcı profilleri ve bakım talepleri tablolarını oluşturur. |
| 14 | `reminders_schema.sql` | Manuel hatırlatıcılar tablosunu oluşturur. |
| 15 | `settings_schema.sql` | Kullanıcı profil alanlarını ve bildirim tercihleri tablosunu oluşturur. |
SQL dosyaları aşağıdaki dizinde bulunmaktadır:

```text
src/main/resources/db/
```

#### Klinik Modülü Bağımlılığı

`clinics_schema.sql`, `veterinarians` tablosuna foreign key alanı eklediği için `appointments_schema.sql` dosyasından sonra çalıştırılmalıdır. Klinik seed dosyaları ise `clinics_schema.sql` dosyasından sonra çalıştırılır. `health_records_schema.sql`, `pets` tablosuna bağımlıdır ve `schema.sql` sonrasında çalıştırılmalıdır.

`clinics_seed.sql` isteğe bağlıdır. Bu dosyadaki eski demo veteriner (Dr. Ahmet Yılmaz), güncel `appointments_seed.sql` dosyasındaki altı örnek veteriner arasında bulunmadığından yeni kurulumda otomatik bağlantı oluşmaz. Demo klinik Veteriner Ara arayüzünde gösterilmez. Klinik listesi için `clinics_real_seed.sql` yeterlidir; randevu modülünün başlangıç verileri bağımsızdır.

Mevcut veritabanında gerekli tablolar zaten varsa veritabanını silmeden eksik klinik şeması ve gerekli seed dosyaları çalıştırılabilir.

**Not:** Klinik arama ve harita özellikleri, randevu oluşturma işleminden bağımsızdır. Listelenen tüm kliniklerde uygulama üzerinden randevu alınabildiği anlamına gelmez. Harita araması da adresin kesin olarak doğrulandığını garanti etmez.

#### Pet Sitter Modülü

Pet Sitter modülü, mevcut kullanıcıların ayrı bir hesap oluşturmadan
evcil hayvan bakım hizmeti sunabilmesini sağlar.

- Bakıcı profili oluşturma, düzenleme ve pasife alma.
- Hizmet türü ve ücret belirleme.
- Bakıcı arama, filtreleme ve profil detaylarını görüntüleme.
- Mesaj içerikli bakım talebi oluşturma.
- Bakım taleplerini kabul etme, reddetme ve iptal etme.
- Mevcut oturum yönetimi ve yetkilendirme altyapısının kullanılması.

Veritabanı kurulumu için `pet_sitters_schema.sql` dosyası
çalıştırılmalıdır. Bu dosya mevcut `users` ve `pets` tablolarına
bağımlıdır.

Oluşturulan tablolar:
- `pet_sitters`
- `pet_sitter_requests`

#### Hatırlatıcılar Modülü

Hatırlatıcılar modülü, evcil hayvanların aşı, bakım,
randevu ve ilaç süreçlerinin tek bir sayfa üzerinden
takip edilmesini sağlar.

Modülün özellikleri:

- Evcil hayvan bazında manuel hatırlatıcı oluşturma.
- Hatırlatıcıları düzenleme ve silme.
- Hatırlatıcıları tamamlandı olarak işaretleme.
- Tamamlanan hatırlatıcıları yeniden etkinleştirme.
- Aşı, bakım, randevu ve ilaç kategorilerine göre filtreleme.
- Yaklaşan ve tamamlanan hatırlatıcıların ayrı listelenmesi.
- Kategori bazlı özet kartları ve kalan gün hesaplaması.
- İnteraktif aylık takvim ve seçilen güne ait kayıtların gösterilmesi.
- Otomatik veteriner randevusu hatırlatıcıları.
- Veteriner değerlendirmesi gerektiren aşıların gösterilmesi.
- API hatalarında diğer modül işlevlerinin çalışmaya devam etmesi.

##### Veritabanı Bağımlılığı

Manuel hatırlatıcılar `reminders` tablosunda saklanır.
Kurulum için `reminders_schema.sql` dosyası çalıştırılmalıdır.

Bu dosya mevcut `users` ve `pets` tablolarına bağımlıdır.

Kullanıcı veya evcil hayvan silindiğinde ilişkili manuel
hatırlatıcılar ON DELETE CASCADE ile otomatik olarak silinir.

##### Otomatik Randevu Entegrasyonu

Veteriner randevuları mevcut randevu API'sinden alınarak
hatırlatıcı listesine ve takvime otomatik olarak yansıtılır.

İptal edilen randevular hatırlatıcı listesinde gösterilmez.
Otomatik randevu kayıtları Randevular modülü üzerinden yönetilir.

Otomatik kayıtlar reminders tablosuna tekrar kaydedilmez.
Böylece veri tekrarının ve senkronizasyon sorunlarının
önüne geçilmesi amaçlanır.

##### Otomatik Aşı Değerlendirmeleri

Aşı değerlendirmeleri mevcut Aşı Takibi modülünden alınır.

Kesin aşı tarihi belirlenemeyen kayıtlar için tahmini
bir tarih oluşturulmaz. Bu kayıtlar veteriner değerlendirmesi
gerektiren aşılar olarak ayrı bir panelde gösterilir.

Tarihi belirlenmemiş değerlendirmeler takvime ve bekleyen
hatırlatıcı sayaçlarına dahil edilmez.

##### Güvenlik

Hatırlatıcı işlemlerinde mevcut oturum yönetimi kullanılır.
Kullanıcılar yalnızca kendilerine ait evcil hayvanlar
ve manuel hatırlatıcılar üzerinde işlem yapabilir.

#### Ayarlar Modülü

Ayarlar modülü, kullanıcıların profil bilgilerini,
bildirim tercihlerini ve hesap güvenliğini tek bir
sayfa üzerinden yönetmesini sağlar.

##### Profil Yönetimi

- Ad, soyad, telefon ve konum bilgilerinin düzenlenmesi.
- E-posta adresi ve üyelik tarihinin görüntülenmesi.
- Profil fotoğrafı yükleme, değiştirme ve kaldırma.
- Profil fotoğrafının ortak üst menüde gösterilmesi.
- Kullanıcıya ait evcil hayvanların listelenmesi.

##### Bildirim Tercihleri

Kullanıcılar aşağıdaki hatırlatma kategorilerini
etkinleştirebilir veya devre dışı bırakabilir:

- Aşı hatırlatmaları
- Bakım hatırlatmaları
- Randevu hatırlatmaları
- İlaç hatırlatmaları

Tercihler veritabanında kullanıcı bazında saklanır.

Kapalı kategorilere ait manuel hatırlatıcı kayıtları
silinmez. Kullanıcı mevcut kayıtlarını yönetmeye
devam edebilir.

Ortak üst menüdeki bildirim paneli gerçek hatırlatıcı,
randevu ve aşı değerlendirmesi verileriyle çalışır.

Bildirim tercihleri uygulama içi bildirimleri kapsar.
E-posta, SMS veya push bildirim gönderimi yapılmaz.

##### Hesap ve Güvenlik

- Mevcut şifre doğrulamasıyla şifre değiştirme.
- Mevcut şifre doğrulamasıyla e-posta değiştirme.
- E-posta benzersizlik kontrolü.
- CSRF token doğrulaması.
- Şifre ve e-posta değişikliği sonrasında mevcut
  oturumun sonlandırılması.
- Hesap silme ve güvenli çıkış işlemleri.

E-posta değişikliğinde yeni adresin sahipliğini
doğrulayan bir e-posta gönderim mekanizması bulunmaz.

##### Veritabanı Bağımlılığı

Ayarlar modülünün kullanılabilmesi için
`settings_schema.sql` dosyası çalıştırılmalıdır.

Bu dosya `users` tablosuna aşağıdaki alanları ekler:

- `phone`
- `location`
- `profile_photo_path`

Bildirim tercihleri için `user_settings` tablosu
oluşturulur.

Varsayılan olarak tüm bildirim kategorileri açıktır.
Kullanıcı hesabı silindiğinde ilişkili tercih kaydı
ON DELETE CASCADE ile otomatik olarak silinir.

##### Kullanıcı Arayüzü

Başarı, hata ve uyarı mesajlarında mevcut ortak
`toast.js` ve `toast.css` altyapısı kullanılır.

Şifre ve e-posta değişikliği sonrasında başarı
mesajı giriş sayfasında gösterilir.

#### Türkçe Arama ve PostgreSQL Gereksinimi

Klinik adı ve ilçe karşılaştırmalarında PostgreSQL tarafında `tr-TR-x-icu` collation kullanılır. Aranan metin ve veritabanındaki değer aynı Türkçe dil kurallarıyla küçük harfe dönüştürülür. Klinik ID değerleri native SQL ile belirlenir, ilgili `Clinic` nesneleri JPQL ile getirilir. Bu yaklaşım EclipseLink ile native SQL sonuçlarının entity eşleştirmesinde karşılaşılan sorunu önler.

PostgreSQL kurulumunda ICU desteği ve aşağıdaki collation bulunmalıdır. pgAdmin üzerinden kontrol edilebilir:

```sql
SELECT collname, collprovider
FROM pg_collation
WHERE collname = 'tr-TR-x-icu';
```

Sorgu sonuç döndürmüyorsa ICU destekli PostgreSQL kurulumu ve ilgili collation sağlanmalıdır. Veritabanının genel dil ayarını değiştirmek gerekmez.

#### Veteriner ve Klinik İlişkisi

`veterinarians.clinic_id`, `clinics.id` alanına bağlı, boş bırakılabilir bir foreign key alanıdır. Mevcut randevu sorguları ve başlangıç verileri `veterinarians.clinic_name` alanına bağımlı olduğu için bu alan korunmuştur. Klinik ve randevu modülleri entegre edilirken mevcut kayıtların eşleştirilmesi, sorguların ve testlerin güncellenmesi sonrasında `clinic_name` alanının kaldırılması değerlendirilecektir.

#### Randevu Modülü Bağımlılığı

Randevu modülü, Hayvanlarım modülündeki `pets` tablosuna
bağımlıdır.

Modüller henüz birleştirilmediyse `schema.sql` dosyasının
`feature/pets-page` branch'indeki sürümü kullanılmalıdır.

Randevular modülünün arayüz üzerinden eksiksiz
kullanılabilmesi için Hayvanlarım modülünün de
uygulamaya dahil edilmesi gerekmektedir.

#### Mevcut Veritabanının Güncellenmesi

Eski veritabanı şemasını kullanan geliştiriciler,
kullanıcı veya evcil hayvan silindiğinde ilişkili
randevuların da otomatik olarak silinmesi için
aşağıdaki SQL sorgusunu çalıştırmalıdır:

```sql
BEGIN;

ALTER TABLE appointments
DROP CONSTRAINT fk_appointment_user,
    ADD CONSTRAINT fk_appointment_user
        FOREIGN KEY (user_id)
        REFERENCES users(id) ON DELETE CASCADE;

ALTER TABLE appointments
DROP CONSTRAINT fk_appointment_pet,
    ADD CONSTRAINT fk_appointment_pet
        FOREIGN KEY (pet_id)
        REFERENCES pets(id) ON DELETE CASCADE;

COMMIT;
```

Yeni kurulumlarda veya CASCADE kuralları zaten tanımlanmış
veritabanlarında bu işlemin yapılmasına gerek yoktur.

`ON DELETE CASCADE`, hesap ve evcil hayvan silme işlemlerinde
veri bütünlüğünü sağlamak amacıyla tercih edilmiştir.
Bu yaklaşım geçmiş randevuları da sildiğinden, ileride
veteriner randevu geçmişi modülü geliştirilirse yeniden
değerlendirilmelidir.

#### Örnek Veteriner ve Randevu Verileri

`appointments_seed.sql` dosyası geliştirme ve test
ortamlarında kullanılmak üzere hazırlanmıştır.

Dosya çalıştırıldığında:

- 6 örnek veteriner oluşturulur.
- Yarından itibaren 7 günlük müsait saat oluşturulur.
- Her veteriner için günlük 12 randevu aralığı oluşturulur.
- Her randevu aralığı 30 dakikadır.
- Boş veritabanında toplam 504 müsait randevu aralığı oluşturulur.
- Saatler Türkiye saat dilimine göre belirlenir.
- Kullanıcılar adına otomatik randevu oluşturulmaz.

Seed dosyası aynı gün içerisinde sıralı olarak yeniden
çalıştırıldığında mükerrer kayıt oluşturmaz.

İleri tarihli müsait saatler eklemek için dosya daha
sonraki günlerde tekrar çalıştırılabilir.

> **Not:** Seed dosyası yalnızca geliştirme ve test
> ortamlarında kullanılmalıdır. Üretim ortamında
> çalıştırılması önerilmez.

### 3. Payara Server'ı Yapılandırın

Payara yönetim paneli:

`http://localhost:4848`

#### JDBC Connection Pool

| Özellik | Değer |
|---|---|
| Pool Name | PetCarePool |
| Resource Type | javax.sql.DataSource |
| Database Driver Vendor | PostgreSQL |
| DatabaseName | petcare_db |
| ServerName | localhost |
| PortNumber | 5432 |
| User / Password | PostgreSQL bağlantı bilgileriniz |

PostgreSQL JDBC sürücüsünün Payara tarafından erişilebilir olduğundan emin olun.

Bağlantıyı **Ping** işlemiyle doğrulayın.

#### JDBC Resource

- **JNDI Name:** `jdbc/PetCareDS`
- **Pool Name:** `PetCarePool`


### Fotoğraf Yükleme Klasörünün Yapılandırılması

Evcil hayvan fotoğrafları ve kullanıcı profil fotoğrafları,
uygulamanın dağıtım klasörü dışında saklanır. Fotoğrafların kaydedileceği dizin `PETCARE_UPLOAD_DIR`
ortam değişkeni üzerinden belirlenir.

Bu değişkenin tanımlanması zorunludur.

İşletim sistemine göre örnek dizinler:

- Windows: `C:\PetCare\uploads`
- Linux: `/var/lib/petcare/uploads`
- macOS: `/Users/Shared/petcare/uploads`
- Docker: `/app/uploads`

Windows PowerShell üzerinden örnek tanımlama:

```powershell
$env:PETCARE_UPLOAD_DIR = "C:\PetCare\uploads"
```

Linux/macOS terminalinde örnek tanımlama:

```bash
export PETCARE_UPLOAD_DIR=/var/lib/petcare/uploads
```

**Önemli:** Ortam değişkeni, Payara Server'ı çalıştıran
işlem tarafından erişilebilir olmalıdır. Değişken
tanımlandıktan sonra Payara Server yeniden başlatılmalıdır.

Uygulama, belirtilen klasör mevcut değilse fotoğraf
kaydedilirken klasörü otomatik olarak oluşturur.
Payara'nın ilgili dizinde yazma ve okuma izinleri
bulunmalıdır.

Docker ortamında fotoğrafların kalıcı olması için
yükleme klasörü bir volume ile eşleştirilmelidir.

Fotoğraf yükleme sınırları:
- Desteklenen formatlar: JPEG ve PNG
- Maksimum dosya boyutu: 5 MB
- Maksimum çözünürlük: 4096 × 4096 piksel

### 4. Projeyi Çalıştırın

Projeyi Maven ile derleyin:

```bash
mvn clean package
```

Oluşan WAR dosyasını Payara üzerinden deploy edin:

```text
target/PetCare.war
```

**Context Root:** `/PetCare`

**Uygulama adresi:**

`http://localhost:8080/PetCare/`

> **Not:** Maven komutu terminalde tanınmıyorsa IntelliJ IDEA üzerinden Maven → Lifecycle → package kullanılabilir.

## Güvenlik

Kullanıcı kimlik doğrulama sisteminde aşağıdaki güvenlik önlemleri uygulanmıştır:

- PBKDF2-HMAC-SHA256 ile şifre hashleme
- 600.000 PBKDF2 iterasyonu
- HttpOnly oturum çerezleri
- 30 dakikalık oturum süresi
- E-posta ve şifre doğrulamaları
- 15 dakikalık pencere içerisinde en fazla 5 başarısız giriş denemesi
- Başarılı giriş sonrasında başarısız deneme sayacının sıfırlanması
- Süresi dolan giriş denemesi kayıtlarının periyodik olarak temizlenmesi

### Rate Limiting Mekanizması

PetCare'de başarısız giriş denemeleri e-posta adresi bazında takip edilmektedir.

Bir e-posta adresi için 15 dakika içerisinde 5 başarısız giriş denemesi gerçekleştiğinde ilgili e-posta adresi geçici olarak engellenmektedir.

Engelleme süresi dolduğunda yeniden giriş yapılabilir.

Giriş denemeleri sunucu belleğinde `ConcurrentHashMap` kullanılarak saklanmaktadır.

Süre kontrolünde `Clock` kullanılması sayesinde zaman bağımlı işlemler birim testlerinde gerçek süreyi beklemeden doğrulanabilmektedir.

Süresi dolan kayıtlar, Jakarta EE zamanlayıcısı aracılığıyla periyodik olarak temizlenmektedir.

## Testler

JUnit 5 ve Mockito kullanılarak kullanıcı kaydı, giriş işlemleri ve rate limiting mekanizması için birim testleri hazırlanmıştır.

Testlerde aşağıdaki durumlar kontrol edilmektedir:

- Geçersiz kayıt bilgilerinin reddedilmesi
- Aynı e-posta adresiyle tekrar kayıt yapılmasının engellenmesi
- Doğru ve yanlış şifreyle giriş işlemleri
- E-posta adreslerinin normalize edilmesi
- Başarısız giriş denemelerinin sayılması
- Beş başarısız giriş denemesinden sonra engelleme
- Başarılı giriş sonrasında sayacın sıfırlanması
- Engelleme süresinin dolması
- Süresi dolan kayıtların temizlenmesi

### Hatırlatıcılar Modülü Testleri

Hatırlatıcılar modülü için JUnit 5 ve Mockito kullanılarak
birim testleri hazırlanmıştır.

Ayrıca API ve arayüz üzerinden aşağıdaki senaryolar
manuel olarak doğrulanmıştır:

- Hatırlatıcı oluşturma, listeleme, düzenleme ve silme.
- Hatırlatıcı tamamlama ve yeniden etkinleştirme.
- Oturum ve kullanıcı yetkilendirme kontrolleri.
- Kategori filtreleri ve takvim senkronizasyonu.
- Otomatik aşı değerlendirmelerinin gösterilmesi.
- Randevu oluşturma ve iptal senkronizasyonu.
- Aşı ve randevu API bağlantı hatalarının yönetilmesi.

Mevcut randevu API'sinde tamamlama işlemi bulunmadığından
tamamlanan otomatik randevu senaryosu henüz uçtan uca
doğrulanmamıştır.

### Ayarlar Modülü Testleri

Ayarlar modülü için JUnit 5 ve Mockito kullanılarak
birim testleri hazırlanmıştır.

Testlerin kapsamı:

- Profil bilgilerinin görüntülenmesi ve güncellenmesi.
- Geçersiz profil bilgilerinin reddedilmesi.
- Varsayılan bildirim tercihlerinin oluşturulması.
- Bildirim tercihlerinin güncellenmesi.
- Oturum ve CSRF token kontrolleri.
- Mevcut şifre doğrulaması.
- Şifre değiştirme işlemleri.
- E-posta değiştirme ve benzersizlik kontrolleri.
- Profil fotoğrafı yükleme, görüntüleme ve kaldırma.
- Geçersiz fotoğraf yükleme isteklerinin reddedilmesi.
- İşlem sonucuna bağlı fotoğraf dosyası temizliği.
- Hesap silme sırasında profil fotoğrafının temizlenmesi.

Testleri çalıştırmak için:

```bash
mvn test
```
