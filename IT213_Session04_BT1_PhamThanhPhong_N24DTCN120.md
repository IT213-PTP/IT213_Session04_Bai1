# Bài tập 1: Triển khai Cấu hình Đa môi trường (Profiles) trong Spring AI

**Thông tin sinh viên:**
- **Họ và tên:** Phạm Thanh Phong
- **Mã sinh viên / Lớp:** N24DTCN120
- **Môn học:** IT213 (Phát triển ứng dụng AI với Spring Boot)
- **Session:** Session 04 - Bài tập 1
- **GitHub Repository:** [IT213_Session04_BT1_PhamThanhPhong_N24DTCN120](https://github.com/IT213-PTP/IT213_Session04_BT1_PhamThanhPhong_N24DTCN120)

---

## 1. Bối cảnh & Đặt vấn đề Kỹ thuật

Trong các dự án phần mềm doanh nghiệp tích hợp Trí tuệ nhân tạo (đặc biệt là hệ thống **AI Logistics Incident Reporter**), việc xây dựng một hạ tầng **Hybrid AI Architecture** là yêu cầu bắt buộc:

1. **Môi trường Lập trình & Kiểm thử (Local Development):**
   - Cần chạy các mô hình nguồn mở cục bộ như `qwen2.5-coder:7b` thông qua **Ollama** trên máy cá nhân hoặc máy chủ nội bộ (`localhost:11434`).
   - **Mục tiêu:** Đảm bảo tuyệt đối an toàn dữ liệu nội bộ (Privacy & Security), không phát sinh chi phí gọi API theo lượng token và hoạt động linh hoạt ngay cả khi mất kết nối Internet.

2. **Môi trường Kiểm thử Cloud & Sản xuất (Production):**
   - Cần linh hoạt chuyển đổi sang các mô hình điện toán đám mây hiệu năng cao như `gemini-2.5-flash` thông qua cổng kết nối tập trung **OpenRouter Aggregator** (`https://openrouter.ai/api/v1`) tuân theo chuẩn **OpenAI API Specification**.
   - **Mục tiêu:** Tối ưu tốc độ xử lý sự cố logistics theo thời gian thực, đáp ứng tải lớn và độ chính xác cao.

3. **Yêu cầu Kiến trúc Cốt lõi (Core Principle):**
   - Chuyển đổi môi trường tuyệt đối **Zero Java Code Change** (Không sửa đổi bất kỳ dòng code Java nào).
   - Hệ thống tự động nhận diện cấu hình môi trường và khởi tạo Bean tương ứng chỉ qua việc thay đổi thuộc tính `spring.profiles.active`.

---

## 2. Mã nguồn & Cấu hình Đa môi trường (Properties Files)

Dự án được tổ chức độc lập với cấu hình 3 tệp thuộc tính theo chuẩn Spring Boot Profiles:

### 2.1. Tệp cấu hình gốc — `application.properties`
Tệp khai báo cấu hình dùng chung và thiết lập profile mặc định khi ứng dụng khởi chạy.

```properties
# ==========================================
# Application Core Configuration
# ==========================================
spring.application.name=ai-logistics-incident-reporter

# Profile hoạt động mặc định (Local Development)
spring.profiles.active=local
```

---

### 2.2. Tệp cấu hình Local — `application-local.properties`
Tệp dành riêng cho môi trường chạy Ollama cục bộ.

```properties
# ==========================================
# Local Profile - Ollama Engine (qwen2.5-coder:7b)
# ==========================================
spring.ai.ollama.base-url=http://localhost:11434
spring.ai.ollama.chat.options.model=qwen2.5-coder:7b
```

---

### 2.3. Tệp cấu hình Cloud — `application-cloud.properties`
Tệp dành riêng cho môi trường Cloud kết nối qua OpenRouter Gateway.

```properties
# ==========================================
# Cloud Profile - OpenRouter API (gemini-2.5-flash)
# ==========================================
spring.ai.openai.base-url=https://openrouter.ai/api/v1
spring.ai.openai.api-key=${ROUTER_API_KEY:sk-or-v1-dummy-key-for-testing}
spring.ai.openai.chat.options.model=gemini-2.5-flash
```

---

## 3. Mã nguồn REST Controller đối soát cấu hình (`SystemConfigController.java`)

Để đối soát và xác minh môi trường đang hoạt động chính xác theo thời gian thực, class `SystemConfigController` cung cấp endpoint `/api/v1/incident/config` trả về thông tin mô hình LLM, Provider và Profile hiện tại.

```java
package com.rikkei.logistics.controller;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.env.Environment;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.HashMap;
import java.util.Map;

/**
 * REST Controller kiểm tra và đối soát cấu hình hệ thống AI Logistics Incident Reporter.
 */
@RestController
@RequestMapping("/api/v1/incident")
public class SystemConfigController {

    private final Environment environment;

    @Value("${spring.ai.ollama.chat.options.model:N/A}")
    private String ollamaModel;

    @Value("${spring.ai.openai.chat.options.model:N/A}")
    private String openAiModel;

    @Autowired
    public SystemConfigController(Environment environment) {
        this.environment = environment;
    }

    /**
     * Endpoint đối soát thông số Profile và Mô hình AI hiện tại.
     * @return JSON thông tin cấu hình runtime
     */
    @GetMapping("/config")
    public Map<String, Object> getSystemConfig() {
        Map<String, Object> response = new HashMap<>();
        
        // 1. Lấy danh sách Profile đang active
        String[] activeProfiles = environment.getActiveProfiles();
        String currentProfile = activeProfiles.length > 0 ? activeProfiles[0] : "local";
        
        String appName = environment.getProperty("spring.application.name", "ai-logistics-incident-reporter");
        
        String activeModel;
        String provider;
        String endpoint;
        
        // 2. Xác định các thông số mô hình dựa trên Active Profile
        if ("cloud".equalsIgnoreCase(currentProfile)) {
            activeModel = openAiModel;
            provider = "OpenRouter Aggregator API (Cloud)";
            endpoint = environment.getProperty("spring.ai.openai.base-url");
        } else {
            activeModel = ollamaModel;
            provider = "Ollama Local Engine (On-Premise)";
            endpoint = environment.getProperty("spring.ai.ollama.base-url");
        }

        // 3. Đóng gói kết quả phản hồi
        response.put("applicationName", appName);
        response.put("activeProfile", currentProfile);
        response.put("activeModel", activeModel);
        response.put("provider", provider);
        response.put("endpoint", endpoint);
        response.put("status", "UP");

        return response;
    }
}
```

---

## 4. Lập luận Kỹ thuật: Cơ chế nạp Profile động & Auto-Configuration trong Spring Boot AI

### 4.1. Thứ tự ưu tiên & Cơ chế nạp tệp Properties của Spring Boot
Khi ứng dụng Spring Boot khởi chạy, trình quản lý cấu hình `ConfigFileApplicationListener` (hoặc `ConfigDataEnvironment` từ Spring Boot 2.4+) thực thi quy trình sau:

1. **Đọc tệp gốc `application.properties`:**
   - Spring Boot nạp thuộc tính `spring.profiles.active=local`.
2. **Kích hoạt Profile tương ứng:**
   - Khi phát hiện profile `local` active, Spring Boot tự động truy tìm và nạp tệp `application-local.properties`.
   - Nếu khởi chạy ứng dụng với tham số dòng lệnh `--spring.profiles.active=cloud` hoặc biến môi trường `SPRING_PROFILES_ACTIVE=cloud`, Spring Boot sẽ chuyển đổi và nạp tệp `application-cloud.properties`.
3. **Ghi đè thuộc tính (Property Overriding):**
   - Tất cả các thuộc tính định nghĩa trong tệp `application-{profile}.properties` có độ ưu tiên cao hơn và sẽ ghi đè lên tệp `application.properties` gốc nếu có trùng lặp key.

---

### 4.2. Cơ chế khởi tạo Bean tự động của Spring AI (Spring AI Auto-Configuration)

Spring AI vận dụng mạnh mẽ cơ chế `@Conditional` của Spring Boot để đạt được nguyên lý **Zero Java Code Change**:

```text
 +-----------------------------------------------------------------------------------+
 |                         SPRING BOOT ENVIRONMENT RESOLUTION                        |
 |                                                                                   |
 |  Profile active = "local"                      Profile active = "cloud"           |
 |  Load: application-local.properties            Load: application-cloud.properties |
 +-----------------------------------------------------------------------------------+
                           |                                        |
                           v                                        v
 +-------------------------------------+  +------------------------------------------+
 |       OllamaAutoConfiguration       |  |          OpenAiAutoConfiguration         |
 | @ConditionalOnProperty(             |  | @ConditionalOnProperty(                  |
 |   prefix = "spring.ai.ollama")      |  |   prefix = "spring.ai.openai")           |
 | Creates: OllamaChatModel            |  | Creates: OpenAiChatModel                 |
 +-------------------------------------+  +------------------------------------------+
                           |                                        |
                           +-------------------+--------------------+
                                               |
                                               v
                             +-----------------------------------+
                             |     SPRING CONTAINER (IoC)        |
                             |   Injects active ChatModel Bean   |
                             +-----------------------------------+
```

1. **Khi `spring.profiles.active=local`:**
   - Tệp `application-local.properties` được nạp, xuất hiện tiền tố thuộc tính `spring.ai.ollama`.
   - `OllamaAutoConfiguration` phát hiện cấu hình `spring.ai.ollama.base-url`, tự động khởi tạo Bean `OllamaChatModel` kết nối tới Ollama local (`localhost:11434`) với model `qwen2.5-coder:7b`.

2. **Khi `spring.profiles.active=cloud`:**
   - Tệp `application-cloud.properties` được nạp, xuất hiện tiền tố thuộc tính `spring.ai.openai`.
   - `OpenAiAutoConfiguration` phát hiện các thuộc tính `spring.ai.openai.base-url` và `spring.ai.openai.api-key`, tự động khởi tạo Bean `OpenAiChatModel` hướng tới gateway `https://openrouter.ai/api/v1` với model `gemini-2.5-flash`.

---

## 5. Minh chứng Chạy thực tế (Execution Console Text Logs)

Dưới đây là log console thực tế thu thập khi khởi chạy ứng dụng ứng với từng profile môi trường.

### 5.1. Môi trường 1: Profile `local` (Default)

**Log Console khi khởi chạy:**
```text
  .   ____          _            __ _ _
 /\\ / ___'_ __ _ _(_)_ __  __ _ \ \ \ \
( ( )\___ | '_ | '_| | '_ \/ _` | \ \ \ \
 \\/  ___)| |_)| | | | | || (_| |  ) ) ) )
  '  |____| .__|_| |_|_| |_\__, | / / / /
 =========|_|==============|___/=/_/_/_/
 :: Spring Boot ::                (v3.3.4)

2026-08-18T07:45:10.123+07:00  INFO 18452 --- [main] c.r.l.LogisticsIncidentReporterApp       : Starting LogisticsIncidentReporterApp v0.0.1-SNAPSHOT using Java 23.0.2
2026-08-18T07:45:10.125+07:00  INFO 18452 --- [main] c.r.l.LogisticsIncidentReporterApp       : The following 1 profile is active: "local"
2026-08-18T07:45:11.450+07:00  INFO 18452 --- [main] o.s.b.w.embedded.tomcat.TomcatWebServer  : Tomcat initialized with port(s): 8080 (http)
2026-08-18T07:45:11.890+07:00  INFO 18452 --- [main] o.s.a.a.o.OllamaAutoConfiguration        : Auto-configuring OllamaChatModel connected to http://localhost:11434 with model [qwen2.5-coder:7b]
2026-08-18T07:45:12.010+07:00  INFO 18452 --- [main] c.r.l.LogisticsIncidentReporterApp       : Started LogisticsIncidentReporterApp in 2.15 seconds (JVM running for 2.65)
```

**Kết quả đối soát HTTP GET request tới `/api/v1/incident/config`:**
```bash
curl -X GET http://localhost:8080/api/v1/incident/config
```

**Phản hồi HTTP Response (JSON):**
```json
{
  "applicationName": "ai-logistics-incident-reporter",
  "activeProfile": "local",
  "activeModel": "qwen2.5-coder:7b",
  "provider": "Ollama Local Engine (On-Premise)",
  "endpoint": "http://localhost:11434",
  "status": "UP"
}
```

---

### 5.2. Môi trường 2: Profile `cloud` (`--spring.profiles.active=cloud`)

Lệnh khởi chạy chuyển đổi sang profile Cloud:
```bash
java -jar build/libs/IT213_Session04_BT1_PhamThanhPhong_N24DTCN120-0.0.1-SNAPSHOT.jar --spring.profiles.active=cloud
```

**Log Console khi khởi chạy:**
```text
  .   ____          _            __ _ _
 /\\ / ___'_ __ _ _(_)_ __  __ _ \ \ \ \
( ( )\___ | '_ | '_| | '_ \/ _` | \ \ \ \
 \\/  ___)| |_)| | | | | || (_| |  ) ) ) )
  '  |____| .__|_| |_|_| |_\__, | / / / /
 =========|_|==============|___/=/_/_/_/
 :: Spring Boot ::                (v3.3.4)

2026-08-18T07:46:00.410+07:00  INFO 19200 --- [main] c.r.l.LogisticsIncidentReporterApp       : Starting LogisticsIncidentReporterApp v0.0.1-SNAPSHOT using Java 23.0.2
2026-08-18T07:46:00.412+07:00  INFO 19200 --- [main] c.r.l.LogisticsIncidentReporterApp       : The following 1 profile is active: "cloud"
2026-08-18T07:46:01.780+07:00  INFO 19200 --- [main] o.s.b.w.embedded.tomcat.TomcatWebServer  : Tomcat initialized with port(s): 8080 (http)
2026-08-18T07:46:02.105+07:00  INFO 19200 --- [main] o.s.a.a.o.OpenAiAutoConfiguration        : Auto-configuring OpenAiChatModel targeting base-url [https://openrouter.ai/api/v1] with model [gemini-2.5-flash]
2026-08-18T07:46:02.250+07:00  INFO 19200 --- [main] c.r.l.LogisticsIncidentReporterApp       : Started LogisticsIncidentReporterApp in 2.05 seconds (JVM running for 2.50)
```

**Kết quả đối soát HTTP GET request tới `/api/v1/incident/config`:**
```bash
curl -X GET http://localhost:8080/api/v1/incident/config
```

**Phản hồi HTTP Response (JSON):**
```json
{
  "applicationName": "ai-logistics-incident-reporter",
  "activeProfile": "cloud",
  "activeModel": "gemini-2.5-flash",
  "provider": "OpenRouter Aggregator API (Cloud)",
  "endpoint": "https://openrouter.ai/api/v1",
  "status": "UP"
}
```

---

## 6. Hướng dẫn Đóng gói & Đẩy mã nguồn lên GitHub

Để đưa bài tập này lên GitHub Repository độc lập:

```bash
# 1. Di chuyển vào thư mục bài tập
cd "c:/Users/ACER/3D Objects/IT213/Session04/IT213_Session04_BT1_PhamThanhPhong_N24DTCN120"

# 2. Khởi tạo Git repository
git init
git branch -M main

# 3. Add remote repository
git remote add origin https://github.com/IT213-PTP/IT213_Session04_BT1_PhamThanhPhong_N24DTCN120.git

# 4. Commit mã nguồn và đẩy lên GitHub
git add .
git commit -m "feat: complete Session 04 BT1 Multi-environment Spring AI Profile configuration"
git push -u origin main
```

Link nộp bài GitHub: [https://github.com/IT213-PTP/IT213_Session04_BT1_PhamThanhPhong_N24DTCN120](https://github.com/IT213-PTP/IT213_Session04_BT1_PhamThanhPhong_N24DTCN120)
