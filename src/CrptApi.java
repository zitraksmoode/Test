import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;

// Класс API с ограничением по числу запросов
public class CrptApi {
    private static final String API_URL = "https://example.com/api/documents/create";

    private final Semaphore semaphore;
    private final ScheduledExecutorService scheduler;
    private final HttpClient httpClient;
    private final int requestLimit;

    // Конструктор с указанием лимита запросов за интервал
    public CrptApi(TimeUnit timeUnit, int requestLimit) {
        this.requestLimit = requestLimit;
        this.semaphore = new Semaphore(requestLimit, true);
        this.scheduler = Executors.newSingleThreadScheduledExecutor();
        this.scheduler.scheduleAtFixedRate(this::refill, 1, 1, timeUnit);
        this.httpClient = HttpClient.newHttpClient();
    }

    // Пополнение лимита запросов
    private void refill() {
        int available = semaphore.availablePermits();
        int toRelease = requestLimit - available;
        if (toRelease > 0) semaphore.release(toRelease);
    }

    // Основной метод отправки документа
    public void createDocument(Document document, String signature) throws Exception {
        semaphore.acquire();
        String docJson = document.toJson();
        String payload = "{\"signature\":\"" + escapeJson(signature) + "\"," + docJson.substring(1);
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(API_URL))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(payload, StandardCharsets.UTF_8))
                .build();
        HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() >= 400) {
            throw new RuntimeException("HTTP error " + response.statusCode() + ": " + response.body());
        }
    }

    // Экранирование для JSON
    private String escapeJson(String s) {
        return s.replace("\\", "\\\\").replace("\"", "\\\"");
    }

    // Модель документа
    public static class Document {
        private String docId;
        private String docType;
        private String participantInn;
        private List<Product> products = new ArrayList<>();

        public String getDocId() { return docId; }
        public void setDocId(String docId) { this.docId = docId; }
        public String getDocType() { return docType; }
        public void setDocType(String docType) { this.docType = docType; }
        public String getParticipantInn() { return participantInn; }
        public void setParticipantInn(String participantInn) { this.participantInn = participantInn; }
        public List<Product> getProducts() { return products; }
        public void setProducts(List<Product> products) { this.products = products; }

        public String toJson() {
            StringBuilder sb = new StringBuilder();
            sb.append("{");
            boolean first = true;
            if (docId != null) { sb.append("\"docId\":\"").append(escapeJson(docId)).append("\""); first = false; }
            if (docType != null) { if (!first) sb.append(","); sb.append("\"docType\":\"").append(escapeJson(docType)).append("\""); first = false; }
            if (participantInn != null) { if (!first) sb.append(","); sb.append("\"participantInn\":\"").append(escapeJson(participantInn)).append("\""); first = false; }
            if (!products.isEmpty()) {
                if (!first) sb.append(",");
                sb.append("\"products\":[");
                for (int i = 0; i < products.size(); i++) {
                    if (i > 0) sb.append(",");
                    sb.append(products.get(i).toJson());
                }
                sb.append("]");
            }
            sb.append("}");
            return sb.toString();
        }

        private String escapeJson(String s) {
            return s.replace("\\", "\\\\").replace("\"", "\\\"");
        }
    }

    // Модель продукта
    public static class Product {
        private String name;
        private int quantity;
        private double price;

        public String getName() { return name; }
        public void setName(String name) { this.name = name; }
        public int getQuantity() { return quantity; }
        public void setQuantity(int quantity) { this.quantity = quantity; }
        public double getPrice() { return price; }
        public void setPrice(double price) { this.price = price; }

        public String toJson() {
            return "{" +
                    "\"name\":\"" + escapeJson(name) + "\"," +
                    "\"quantity\":" + quantity + "," +
                    "\"price\":" + price +
                    "}";
        }

        private String escapeJson(String s) {
            return s.replace("\\", "\\\\").replace("\"", "\\\"");
        }
    }

    // Пример использования
    public static void main(String[] args) {
        CrptApi api = new CrptApi(TimeUnit.SECONDS, 2);

        Document doc = new Document();
        doc.setDocId("DOC-001");
        doc.setDocType("in");
        doc.setParticipantInn("1234567890");

        Product p = new Product();
        p.setName("Товар");
        p.setQuantity(2);
        p.setPrice(99.99);

        doc.getProducts().add(p);

        try {
            api.createDocument(doc, "signature123");
            System.out.println("Документ отправлен успешно");
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}
// мог добавить тестирование, но все надо в одном файле и из-за этого не могу JUnit использовать)
// Комментарии расписал, долго писал потому что,
// думал как оптимизировать код и сделать его более лаконичным, а то изначально у меня был монстр на 250 строк :)
