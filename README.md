<!-- Owner: Bahadır Kurt -->
# MovieLens Database Project

CEN 317E Database Systems dönem projesi. Uygulamanın web katmanı Spring Boot, veritabanı MySQL 8.4. SQL sorguları MySQL Connector/J üzerinden `java.sql` ile çalışır.

## Yerel kurulum

Java 17 veya üzeri, Maven ve Docker Compose gerekir.

1. `.env.example` dosyasını `.env` adıyla kopyala ve iki parola alanını doldur. Docker Compose ve aşağıdaki komutların okuyabilmesi için değerleri kabuk uyumlu biçimde yaz.
2. Proje klasöründe şu komutları çalıştır:

   ```sh
   docker compose up -d --wait mysql
   ```

   İlk kurulumda Docker, `db/` içindeki şemayı ve iki örnek film kaydını yükler.
3. Uygulamayı çalıştır:

   ```sh
   set -a
   . ./.env
   set +a
   mvn spring-boot:run
   ```

4. [Film kataloğunu](http://localhost:8080/) aç. Film adı, yıl ve tür filtrelerini birlikte kullanabilirsin. Detaylar için film adına, güncellemek veya silmek için **Düzenle** düğmesine tıkla.

Docker Desktop, `mounts denied` hatası verirse **Settings → Resources → File sharing** bölümünden projenin `db` klasörünü paylaş ve kurulum komutunu tekrar çalıştır.

Docker dışında çalışan bir MySQL sunucusuna bağlanmak için `MYSQL_USER`, `MYSQL_PASSWORD` ve `MOVIELENS_DB_URL` ortam değişkenlerini ayarla ve şema dosyasını hedef veritabanına uygula.

## Kişisel hesaplar

Yeni kurulumda şifre sütunu şemaya dahildir. Eski MySQL biriminde uygulamayı başlatmadan önce proje kökünde şu komutu çalıştır. Komut eksik sütunu ekler ve mevcut kullanıcıları korur.

```sh
docker compose exec -T mysql sh -c 'MYSQL_PWD="$MYSQL_PASSWORD" mysql -u "$MYSQL_USER" "$MYSQL_DATABASE"' < db/migrations/01-user-password.sql
```

[Hesabım](http://127.0.0.1:8080/profile.html) sayfasında kullanıcı adı ve şifreyle kayıt olabilir, giriş yapabilir, görünen adını ve biyografini değiştirebilirsin. Şifreler PBKDF2 ile özetlenir. Hesap silme için şifre gerekir. Bağlı puan, etiket veya izleme listesi varsa veritabanı silmeyi engeller. Çıkış sonrası uygulama varsayılan örnek hesaba döner.

Örnek hesaplar ortak kullanılır ve profilleri değiştirilemez. MovieLens arşivinden alınan anonim kullanıcılar oturum açamaz. Uygulama açıkken `python3 -B scripts/check_users.py` ile iki bağımsız oturumda geçici bir profil üzerinden hesap işlemlerini test edebilirsin.

## İki örnek hesapla izleme listeleri

İlk kurulumda iki örnek hesap otomatik eklenir. Mevcut bir veritabanında sadece kullanıcıları eklemek için proje kökünde şu komutu çalıştır:

```sh
sed -n '/^INSERT INTO users/,$p' db/02-sample-data.sql | docker compose exec -T mysql sh -c 'MYSQL_PWD="$MYSQL_PASSWORD" mysql -u "$MYSQL_USER" "$MYSQL_DATABASE"'
```

1. Üst menüde `@bahadir_demo` ile bir özel liste ve bir herkese açık liste oluştur. Katalogdan listelerine film ekle.
2. `@deniz_demo` hesabına geç. **Benim listelerim** yalnızca Deniz’in listelerini gösterir. **Diğer kullanıcıların açık listeleri** bölümünde Bahadır’ın herkese açık listesini açıp filmlerini görebilirsin.
3. Bahadır’a dönüp listeyi özel yap. Deniz’e geçince liste artık görünmez. Ayrı oturumları aynı anda denemek için normal ve gizli pencere kullan.

Bu seçim yalnızca yerel demo içindir. Şifre sorulmaz, aynı tarayıcı oturumundaki sekmeler seçimi paylaşır. `GET /api/demo-user` seçimi döndürür. `PUT /api/demo-user` yalnızca iki örnek kullanıcıdan birini kabul eder. Liste sahibi sunucu oturumundan belirlenir. `GET /api/watchlists?shared=true` diğer aktif kullanıcıların açık listelerini döndürür. Başkasının özel listesini okumak veya başkasının listesine yazmak 404 döndürür.

Uygulama çalışırken `python3 scripts/check_watchlists.py` iki ayrı oturumda görünürlüğü ve yazma izinlerini sınar. Test, oluşturduğu geçici listeleri sonunda siler.

## Başlangıç şeması

| Sorumlu | Ana tablolar |
| --- | --- |
| Bahadır | `movies`, `watchlists` |
| Berna | `users`, `ratings` |
| Efe | `genres`, `tags` |

`movie_genres` ve `watchlist_movies` ilişki tablolarıdır. Film kataloğu başlangıçta iki örnek kayıt kullanır.

## Film API’si

- `GET /api/movies?q=Train&year=2024` adında Train geçen 2024 filmlerini listeler. Her iki filtre isteğe bağlıdır. Sonuçlar başlığa ve film kimliğine göre sıralanır. Varsayılan yanıt ilk 20 filmi dizi olarak verir.
- `GET /api/movies?page=2` ile 20 filmlik sayfalar alınır. Yanıt `items`, `page`, `pageSize`, `total` ve `totalPages` alanlarını içerir. `q` ve `year` filtreleriyle kullanılabilir.
- `GET /api/movies/{id}` tek film getirir.
- `POST /api/movies` film ekler. `PUT /api/movies/{id}` kaydın tüm alanlarını günceller. Örnek JSON gövdesi:

  ```json
  {"title":"Örnek film","releaseYear":2024,"imdbId":null,"tmdbId":null}
  ```

- `DELETE /api/movies/{id}` başarılı olduğunda 204 döner. Puan, etiket veya izleme listesi bağlantısı varsa silme işlemi 409 döner.

## Ekip çalışması

Her üye bir özellik dalında çalışır ve değişikliğini pull request ile `main` dalına önerir. Şema değişikliklerini ekipçe inceleyin. Yerel bağlantı parolaları `.env` dosyasında tutulur ve Git tarafından yok sayılır.

## Teslim ve sunum

- Her dosyanın başındaki `Owner` alanına dosyayı yazan ekip üyesinin adını girin.
- Değerlendirme formu 6 ana tablo ve tablo başına 5 anahtar olmayan sütun istiyor. Teslim yönergesinde 3 tablo ve 3 sütun yazıyor. Başlangıç şeması değerlendirme formundaki 6/5 şartına göre hazırlandı.
- Overview sayfasında tablo sahiplerini işaretleyin. Her üye için ayrı bir sayfa açıp anahtarları, sütun tiplerini ve doğrulanmış CRUD durumlarını kaydedin. Raporu ve formdaki açıklamaları ekip üyeleri kendi cümleleriyle yazmalı.
- Kaynak kodu, raporu, sunumu, doldurulmuş değerlendirme formunu ve GitHub bağlantısını tek ZIP paketine koyun. Bağımlılıkları ve derleme çıktılarını pakete dahil etmeyin.
- Sunumda ER diyagramını, 3NF örneğini, tablo başına satır sayısını ve her üye için gerçek CRUD SQL'i ile bir JOIN, GROUP BY/HAVING veya alt sorgu örneğini gösterin. Canlı demoda arama, filtreleme, ekleme, güncelleme, silme ve bir doğrulama örneği gösterin.

## MovieLens veri aktarımı

MySQL çalışırken proje kökünde Python 3 ile aşağıdaki komutları çalıştır. Betik Docker Compose üzerinden MySQL'e bağlanır.

```sh
mkdir -p target
curl -fsSL https://files.grouplens.org/datasets/movielens/ml-latest-small.zip -o target/ml-latest-small.zip
python3 scripts/import_movielens.py
```

[GroupLens MovieLens Latest Small](https://grouplens.org/datasets/movielens/latest/) arşivindeki `movies.csv` ve `links.csv` dosyaları film adına, yıla, IMDb ve TMDB numaralarına kaynak olur. Kullanım koşulları ve atıf bilgileri arşivdeki README dosyasındadır.

Aynı komut `movies.csv` içindeki türleri ve film bağlantılarını, `ratings.csv` içindeki puanları ve `tags.csv` içindeki etiketleri de yükler. Tür belirtilmeyen filmlere yapay bir tür eklenmez. MovieLens Small kullanıcıları `ml_small_` önekiyle anonim kaydedilir. Bunlar örnek web kullanıcısından ayrıdır. Arşivdeki etiketler herkese açık ve onaylı olarak yüklenir. Katalogdaki detay penceresi yalnızca herkese açık, onaylı etiketlerden en çok kullanıcıya sahip sekizini gösterir.

Mevcut kurulumlarda aktarım betiğini yeniden çalıştırın. Betik eksik `movies.movielens_id` ve `users.movielens_id` sütunlarını ekler. Bu sütunlar kaynak kimliklerini tutar. Uygulamanın yabancı anahtarları her zaman yerel `movie_id` ve `user_id` değerlerini kullanır. Örneğin CSV'deki 1 numaralı film yerel veritabanında 3 numaralı film olabilir.

Aynı arşivi tekrar yükleyince mevcut kayıtlar korunur. Eksik kayıtlar tekrar eklenir. Puanları kullanıcı ve film çiftiyle, etiketleri kullanıcı, film, zaman ve etiket metniyle eşleştiriyoruz. Şema değişikliklerini takiben veriler tek işlemde yazılır. Çıktıda her tablo için yeni kayıt sayısı görünür. Bu betik yalnızca `ml-latest-small` içindir.

### Katalog sorguları

- `GET /api/movies/genres` etkin türleri döndürür.
- `GET /api/movies?page=1&genre=Comedy&year=1995&q=the` tür, yıl ve ad filtrelerini birlikte uygular.
- `GET /api/movies/{id}/community` yerel film kimliğine göre ortalama puanı, oy sayısını, türleri ve etiketleri getirir. Puan yoksa `average` değeri `null`, `votes` değeri sıfırdır.

## Veritabanı kontrolleri

Proje kökünde MySQL çalışırken aşağıdaki komutla sekiz tablonun güncel kayıt sayılarını, indekslenmemiş sütunları ve anahtar ilişkilerini inceleyebilirsin. Sorgu sonuçları yerel veritabanından gelir.

```sh
docker compose exec -T mysql sh -c 'MYSQL_PWD="$MYSQL_PASSWORD" mysql --default-character-set=utf8mb4 -u "$MYSQL_USER" "$MYSQL_DATABASE"' < scripts/database_checks.sql
```

İkinci sonuç kümesi indeksli sütunları dışarıda bırakır. Örneğin benzersiz kullanıcı adı bu sayıma girmez. Zaman damgaları dahil ve hariç iki ayrı sayı gösterilir. Bu teknik sayım, öğretim ekibinin notlandırma kararından bağımsızdır.

### Tablo ilişkileri

```mermaid
erDiagram
    users ||--o{ watchlists : owns
    watchlists ||--o{ watchlist_movies : contains
    movies ||--o{ watchlist_movies : appears_in
    movies ||--o{ movie_genres : classified_as
    genres ||--o{ movie_genres : groups
    users ||--o{ ratings : rates
    movies ||--o{ ratings : receives
    users ||--o{ tags : writes
    movies ||--o{ tags : receives

    users {
        bigint user_id PK
        varchar username UK
    }
    watchlists {
        bigint watchlist_id PK
        bigint user_id FK
        varchar title
        boolean is_public
    }
    watchlist_movies {
        bigint watchlist_id PK,FK
        bigint movie_id PK,FK
        timestamp added_at
    }
    movies {
        bigint movie_id PK
        varchar title
        smallint release_year
    }
    genres {
        bigint genre_id PK
        varchar name UK
    }
    movie_genres {
        bigint movie_id PK,FK
        bigint genre_id PK,FK
    }
    ratings {
        bigint user_id PK,FK
        bigint movie_id PK,FK
        decimal score
    }
    tags {
        bigint tag_id PK
        bigint user_id FK
        bigint movie_id FK
        varchar tag_text
    }
```

Diyagram anahtarları ve seçili sütunları gösterir. Tüm alanlar ve silme kuralları için [şemaya](db/01-schema.sql) bak.

### Sorguları arayüzle karşılaştırma

Temiz kurulumda izleme listeleri boştur. MovieLens aktarımından sonra örnek hesapla bir liste oluştur ve katalogdan bir film ekle. Film sayısının sıfır olduğu durumu görmek için ikinci bir listeyi boş bırak.

```sh
docker compose exec -T mysql sh -c 'MYSQL_PWD="$MYSQL_PASSWORD" mysql --default-character-set=utf8mb4 -u "$MYSQL_USER" "$MYSQL_DATABASE"' < scripts/demo.sql
```

[Demo sorgularında](scripts/demo.sql) ilk sonuç katalogdaki film adı aramasına, ikincisi listeyi açtığında gördüğün filmlere, üçüncüsü liste başlığının yanındaki film sayısına karşılık gelir. Boş listede `LEFT JOIN` listeyi korur, `COUNT(wm.movie_id)` yalnızca dolu film kimliklerini sayar.

Örneğin `watchlist_movies` için film adı yalnızca `movie_id` değerine, liste başlığı yalnızca `watchlist_id` değerine bağlıdır. İkisini de ilişki tablosuna kopyalamak bileşik anahtarın bir parçasına bağımlılık yaratır. Bu nedenle adları kendi tablolarında tutuyoruz. İlişki tablosundaki `added_at` ise belirli bir filmin belirli bir listeye ne zaman eklendiğini ifade eder.

## Kişisel film puanları

Film adına tıklayıp 0,5–5 aralığında yarım puan adımlarıyla oy verebilirsin. Yorum ve spoiler işareti seçime bağlıdır. Puan ile yorum aynı kayıtta tutulur ve birlikte silinir. Kişisel yorum yalnızca seçili örnek hesabın detay formunda görünür. Örnek hesaplar arasında parola olmadan geçiş yapılabilir.

- `GET /api/movies/{id}/rating` seçili hesabın puanını getirir. Puanı yoksa `score` alanı `null` döner.
- `PUT /api/movies/{id}/rating` yeni puanı ekler veya var olan puanı günceller. Örnek gövde: `{"score":4.5,"review":"Müzikleri çok iyi.","spoilers":false}`.
- `DELETE /api/movies/{id}/rating` yalnızca seçili hesabın oyunu ve yorumunu kaldırır.

Uygulama çalışırken `python3 -B scripts/check_ratings.py` iki oturumla puan doğrulamasını, kayıt işlemlerini, oy sayısını ve ortalamayı kontrol eder. Test kendi geçici filmini ve puanlarını temizler.

## Türler ve kişisel etiketler

[Türler ve etiketler](http://127.0.0.1:8080/labels.html) sayfasında tür adı, açıklama, sıralama önceliği, durum ve bağlı film sayısı görünür. Katalog türleri film kayıtları gibi ortak düzenlenir. Türün adını değiştirmek tüm bağlı filmleri etkiler. Katalogda türü pasife almak film bağlantılarını korur. Yalnızca boş türler silinebilir.

Film kataloğunda bir film adına tıkla. **Film türlerini düzenle** bölümünde türleri işaretleyip kaldırabilirsin. Her değişiklik anında kaydedilir. **Etiketlerim** bölümünden o filme kişisel bir etiket ekleyebilir, düzenleyebilir veya silebilirsin. Tüm kişisel etiketlerin tür yönetimi sayfasının **Etiketlerim** sekmesinde de görünür.

Etiket sahibi sunucudaki oturumdan belirlenir. Örnek hesapları kullananlar ilgili hesabın etiketlerini paylaşır. Yeni etiketler varsayılan olarak özeldir. Herkese açık seçeneği işaretlense bile yalnızca onaylı etiketler toplulukta görünür. Onaylı etiket metni değişirse yeniden onay gerekir. Moderasyon ekranı bu sürümde bulunmuyor.

| API | İşlem |
| --- | --- |
| `GET /api/genres` | Pasif türler dahil yönetim listesi ve film sayıları |
| `POST /api/genres` | Tür oluşturma |
| `PUT /api/genres/{id}`, `DELETE /api/genres/{id}` | Tür düzenleme ve bağlantısız türü silme |
| `GET /api/movies/{movieId}/genres` | Filmle ilişkili tür kimlikleri |
| `PUT /api/movies/{movieId}/genres/{id}`, `DELETE /api/movies/{movieId}/genres/{id}` | Türü filme bağlama ve bağlantıyı kaldırma |
| `GET /api/tags`, `GET /api/tags?movieId=3` | Oturum sahibinin tüm etiketleri veya tek filme ait etiketleri |
| `POST /api/movies/{movieId}/tags` | Etiket oluşturma |
| `PUT /api/tags/{id}`, `DELETE /api/tags/{id}` | Kendi etiketini güncelleme ve silme |

Yerel uygulama çalışırken `python3 -B scripts/check_labels.py` ile geçici film, tür ve etiket kayıtlarında ilişki kısıtlarını, filtreleri ve iki ayrı oturumun etiket izinlerini kontrol edebilirsin.
