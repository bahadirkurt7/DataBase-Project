<!-- Owner: TODO (team member responsible for this file) -->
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
