# EAI Integration Assignment

Java 17 기반 주문·회계·배송 시스템 연계 애플리케이션

XML 주문 데이터를 REST API로 수신하여 Oracle DB에 저장하고, 주문별 영수증을 FTP로 전송하며, 배송 정보를 별도의 Oracle DB에 주기적으로 연계합니다. 업무별 처리 상태와 오류를 REST API로 조회할 수 있습니다.

## 1. 주요 기능

| 업무 | 구현 내용 |
| --- | --- |
| 초기화 | 제공 API 호출, Basic Authentication, AES-128 접속 정보 복호화, Base64/EUC-KR 샘플 XML 디코딩 |
| 주문 | XML 수신, 고객·상품 매핑, 주문 ID 생성, JDBC 트랜잭션 저장 |
| 회계 | 주문별 UTF-8 영수증 생성, FTP 신규 업로드 및 파일명·크기 확인 |
| 배송 | 주기적인 주문 조회, 배송 ID 생성, 배송 DB 저장 및 중복 확인 |
| 장애 복구 | 조건부 상태 UPDATE, 최신 상태 재조회, 로컬 FTP 전송 이력 활용 |
| 모니터링 | 전체 통계, 개별 주문 상태, 최근 실행 오류 및 FTP 전송 보류 조회 |

## 2. 기술 스택

- Java 17, Maven
- Java HttpServer, Java HttpClient
- Oracle JDBC (ojdbc11), PreparedStatement
- Apache Commons Net (FTP)
- Jackson (JSON), DOM (XML)
- SLF4J, Logback
- JUnit 5

별도의 웹 프레임워크 없이 필요한 라이브러리만 사용합니다. `Main`에서 객체를 생성하고 생성자 기반 의존성 주입으로 구성 요소를 연결합니다.

## 3. 시스템 아키텍처

```mermaid
flowchart TD
    INIT[ApplicationInitializer] --> MAIN[Main / Composition Root]
    CLIENT[XML 주문 요청] --> API[Java HttpServer]
    MAIN -. 구성 .-> API
    MAIN -. 구성 .-> RS[ReceiptScheduler]
    MAIN -. 구성 .-> SS[ShipmentScheduler]
    API --> OS[OrderService]
    OS --> MAP[XML Parser / OrderMapper]
    MAP --> OR[OrderRepository]
    OR --> ODB[(ORDER_TB)]
    RS --> R[ReceiptService]
    R --> OR
    R --> FILE[ReceiptFileGenerator]
    FILE --> FTP[FTP 신규 업로드]
    R --> HIST[(로컬 전송 이력)]
    SS --> S[ShipmentService]
    S --> OR
    S --> SR[ShipmentRepository]
    SR --> SDB[(SHIPMENT_TB)]
    R --> STATUS[OrderStatusService]
    S --> STATUS
    STATUS --> OR
    API --> MON[Monitoring / OrderDetail]
    MON --> OR
    MON --> SR
    MON --> HIST
    R --> ERR[최근 오류 저장소]
    S --> ERR
    MON --> ERR
```

회계와 배송은 별도의 스케줄러 스레드에서 독립적으로 처리합니다. 회계 전송이 보류되더라도 배송 업무는 진행할 수 있습니다. 각 스케줄러는 `scheduleWithFixedDelay`를 사용하여 이전 실행이 종료된 후 설정된 간격만큼 지나면 다음 작업을 시작합니다.

## 4. 프로젝트 구조

```text
src/
├── main/
│   ├── java/com/example/eai/
│   │   ├── Main.java
│   │   ├── api/          # HTTP 서버 및 요청 처리
│   │   ├── bootstrap/    # 초기화 및 실행 컨텍스트
│   │   ├── client/       # 제공 API 호출
│   │   ├── config/       # 환경변수 및 스케줄러 설정
│   │   ├── crypto/       # AES 복호화
│   │   ├── database/     # Oracle 연결 및 연결 확인
│   │   ├── decoder/      # 샘플 데이터 디코딩
│   │   ├── ftp/          # FTP 연결, 조회 및 신규 업로드
│   │   ├── mapper/       # 주문 및 배송 데이터 변환
│   │   ├── model/        # 업무 데이터 및 상태 모델
│   │   ├── monitoring/   # 통계, 개별 주문 및 오류 조회
│   │   ├── parser/       # XML 및 API 응답 파싱
│   │   ├── receipt/      # 영수증 파일 생성
│   │   ├── repository/   # DB 및 로컬 이력 저장소
│   │   ├── scheduler/    # 주기적 업무 실행
│   │   ├── service/      # 업무 처리 및 상태 변경
│   │   └── util/         # 주문·배송 ID 생성
│   └── resources/        # 로깅 설정
└── test/java/            # 단위 및 HTTP API 테스트
```

## 5. 실행 방법

### 5.1 사전 준비

- JDK 17 및 Maven 3.x
- 제공 API, Oracle DB, FTP에 접근 가능한 네트워크
- 발급받은 API 인증 정보 및 지원자 정보

```bash
java -version
mvn -version
mvn clean package
```

IntelliJ IDEA에서는 Maven 프로젝트로 열고 Project SDK를 Java 17로 설정합니다. Maven 창의 Lifecycle에서 `clean`, `package`를 순서대로 실행할 수도 있습니다.

### 5.2 환경변수

`Run → Edit Configurations → Main → Environment variables`에서 설정합니다. 아래 값은 예시이며 실제 인증 정보는 별도로 입력해야 합니다. `.env.example`은 설정 참고용이며 프로그램이 자동으로 읽는 파일은 아닙니다.

| 환경변수 | 기본값 또는 입력값 | 설명 |
| --- | --- | --- |
| EAI_APPLICANT_NAME | 필수 | 지원자 한글 이름 |
| EAI_APPLICANT_PHONE | 필수 | 전화번호 (`010-0000-0000` 형식) |
| EAI_APPLICANT_EMAIL | 필수 | 이메일 |
| EAI_API_URL | 필수 | 제공 API HTTPS 주소 |
| EAI_API_USERNAME | 필수 | API 사용자명 |
| EAI_API_PASSWORD | 필수 | API 비밀번호 |
| EAI_API_PORT | 8080 | 로컬 HTTP 포트 |
| EAI_RECEIPT_ENABLED | false | 회계 스케줄러 활성화 |
| EAI_RECEIPT_DELAY | 30 | 회계 반복 간격(초) |
| EAI_RECEIPT_BATCH_SIZE | 10 | 회계 배치 최대 건수 |
| EAI_SHIPMENT_ENABLED | false | 배송 스케줄러 활성화 |
| EAI_SHIPMENT_DELAY | 30 | 배송 반복 간격(초) |
| EAI_SHIPMENT_BATCH_SIZE | 20 | 배송 배치 최대 건수 |
| EAI_FTP_NO_OVERWRITE_CONFIRMED | false | FTP 신규 업로드 정책 확인 여부 |

최초 실행은 두 스케줄러를 비활성화한 상태로 `com.example.eai.Main`을 실행하여 초기화 및 조회 API를 확인합니다. 서버는 `127.0.0.1:8080`에 바인딩됩니다(포트 변경 가능).

실제 연계는 기존 DB 상태와 로컬 이력 파일을 확인한 후에만 활성화합니다. 다음은 소규모 검증용 설정입니다.

```properties
EAI_FTP_NO_OVERWRITE_CONFIRMED=true
EAI_RECEIPT_ENABLED=true
EAI_RECEIPT_DELAY=120
EAI_RECEIPT_BATCH_SIZE=1
EAI_SHIPMENT_ENABLED=true
EAI_SHIPMENT_DELAY=120
EAI_SHIPMENT_BATCH_SIZE=1
```

두 스케줄러는 초기 지연 5초 후 실행되며, 일회성 작업이 아니므로 검증 완료 후 종료하거나 비활성화하여 재실행합니다. FTP 정책 확인 플래그는 서버 정책을 확인한 경우에만 활성화합니다.

**주의:** 기존 주문 XML을 다시 POST하면 신규 주문 ID가 생성될 수 있습니다. 기존 환경을 재사용할 때는 먼저 주문 건수와 상태를 확인하고 중복 제출하지 않습니다. 기존 `data/receipt-history/`를 삭제하거나 유실한 상태에서 자동 전송을 시작하지 않습니다. 특히 새로 clone한 저장소에는 이력이 포함되지 않으므로 기존 지원자 DB에 연결하는 경우 회계 스케줄러를 비활성화한 채 보류 이력을 안전하게 복원하고 확인해야 합니다. O001의 전송 여부가 확인되기 전에는 재전송하지 않습니다.

## 6. REST API

| Method | Path | 설명 |
| --- | --- | --- |
| POST | `/api/orders` | XML 주문 수신 및 저장 |
| GET | `/api/health` | 애플리케이션 실행 상태 |
| GET | `/api/monitoring` | DB 상태별 건수, 업무 통계 및 스케줄러 상태 |
| GET | `/api/orders/{orderId}` | 개별 주문 연계 상태, 배송 ID 및 오류 |
| GET | `/api/monitoring/errors` | 최근 실행 오류 및 FTP 보류 이력 |

### 6.1 주문 수신

요청 본문은 `HEADER`, `ITEM` 요소로 구성된 XML fragment이며, 서버가 내부적으로 ROOT 요소를 추가합니다. UTF-8(기본값)과 EUC-KR을 지원하고 최대 요청 본문은 1 MiB입니다.

아래는 가상 데이터 예시입니다. **실제 제공 DB에 신규 주문이 저장되는 요청이므로 단순 조회 검증 목적으로 실행하지 않습니다.**

```xml
<HEADER>
    <USER_ID>U001</USER_ID>
    <NAME>테스트고객</NAME>
    <ADDRESS>테스트주소</ADDRESS>
</HEADER>
<ITEM>
    <USER_ID>U001</USER_ID>
    <ITEM_ID>I001</ITEM_ID>
    <ITEM_NAME>테스트상품</ITEM_NAME>
    <PRICE>1000</PRICE>
</ITEM>
```

Windows PowerShell에서 가상 XML 파일을 준비한 경우의 호출 예시:

```powershell
curl.exe -X POST "http://127.0.0.1:8080/api/orders" -H "Content-Type: application/xml; charset=UTF-8" --data-binary "@sample.xml"
```

응답은 전체 상품 건수, 매핑 성공·실패 건수, 저장 건수, 생성된 주문 ID 및 매핑 오류를 제공합니다. 일부 매핑 실패가 발생하더라도 정상 매핑된 주문은 하나의 DB 트랜잭션으로 저장합니다.

| HTTP 상태 | 의미 |
| --- | --- |
| 200 | 정상 처리 또는 일부 매핑 성공 |
| 400 | 잘못된 XML 또는 요청 본문 |
| 404 | 존재하지 않는 경로/주문 |
| 405 | 허용되지 않은 Method |
| 413 | 요청 본문 크기 초과 |
| 415 | 지원하지 않는 Content-Type |
| 422 | 정상 매핑된 주문 없음 |
| 500 | 내부 처리 또는 저장 오류 |
| 503 | 개별 주문/이력 조회에 필요한 저장소 이용 불가 |

### 6.2 조회 API

```powershell
Invoke-RestMethod -Uri 'http://127.0.0.1:8080/api/health'
Invoke-RestMethod -Uri 'http://127.0.0.1:8080/api/monitoring' | ConvertTo-Json -Depth 10
Invoke-RestMethod -Uri 'http://127.0.0.1:8080/api/orders/O003' | ConvertTo-Json -Depth 10
Invoke-RestMethod -Uri 'http://127.0.0.1:8080/api/monitoring/errors' | ConvertTo-Json -Depth 10
```

실제 자동 연계 성공 주문의 조회 예시(발췌):

```json
{
  "orderId": "O003",
  "orderStatus": "SHIPPED",
  "orderSaved": true,
  "receiptCompleted": true,
  "shipmentCompleted": true,
  "integrationCompleted": true,
  "shipmentId": "S003",
  "receiptReviewRequired": false,
  "shipmentRecordConsistent": true,
  "recentErrors": []
}
```

전체 모니터링은 업무별 실행 횟수, 성공·실패·건너뛴 건수, 처리 시간 등을 제공합니다. 처리 대상이 없는 경우 성공률은 null로 반환합니다. 최근 오류는 최대 200건의 메모리 이력이며 재시작 시 초기화됩니다. FTP 보류 이력은 로컬 파일에서 별도로 조회합니다.

## 7. 데이터 및 상태 관리

### 7.1 DB 설계

제공된 테이블을 그대로 사용하며 별도 테이블 생성이나 스키마 변경을 수행하지 않습니다. 모든 DB 업무는 SELECT, INSERT, UPDATE로 구성합니다.

| 테이블 | 복합 기본키 | 용도 |
| --- | --- | --- |
| ORDER_TB | ORDER_ID + APPLICANT_KEY | 주문 정보 및 처리 상태 |
| SHIPMENT_TB | SHIPMENT_ID + APPLICANT_KEY | 배송 정보 |

모든 조회 및 상태 변경은 지원자 식별키로 범위를 제한합니다. 주문 ID는 `O001`부터, 배송 ID는 `S001`부터 각 저장소의 기존 최대 번호를 기준으로 생성합니다. ID의 범위는 001~999이며, 단일 애플리케이션 인스턴스에서 동시 저장을 제어합니다.

### 7.2 상태 전이

```mermaid
stateDiagram-v2
    [*] --> RECEIVED
    RECEIVED --> RECEIPT_UPLOADED: 회계 완료
    RECEIVED --> SHIPMENT_SAVED: 배송 완료
    RECEIPT_UPLOADED --> SHIPPED: 배송 완료
    SHIPMENT_SAVED --> SHIPPED: 회계 완료
```

| 상태 | 회계 완료 | 배송 완료 |
| --- | --- | --- |
| RECEIVED | X | X |
| RECEIPT_UPLOADED | O | X |
| SHIPMENT_SAVED | X | O |
| SHIPPED | O | O |

`SHIPPED`는 실제 상품 배송 완료가 아니라 회계 FTP 및 배송 DB 연계가 모두 완료되었다는 의미입니다.

### 7.3 동시성 제어

두 스케줄러가 동일 주문의 상태를 동시에 변경할 수 있으므로 기존 상태를 WHERE 조건에 포함하는 낙관적 동시성 제어를 적용합니다.

```sql
UPDATE ORDER_TB
SET STATUS = ?
WHERE ORDER_ID = ?
  AND APPLICANT_KEY = ?
  AND STATUS = ?
```

변경 행이 0건이면 최신 상태를 재조회하고 완료된 업무를 보존하는 다음 상태를 계산하여 최대 3회 UPDATE를 시도합니다. FTP 업로드나 배송 INSERT 자체를 이 충돌 복구 과정에서 다시 실행하지 않습니다.

## 8. 장애 복구 및 중복 처리 방지

### 8.1 FTP 전송 이력

영수증은 `receipts/`에 UTF-8 텍스트로 생성하며 파일명은 `지원자이름_영수증_주문ID.txt` 형식입니다. FTP는 목록 조회와 신규 업로드만 사용하며 다운로드, 덮어쓰기, 이름 변경, 삭제는 수행하지 않습니다.

업로드 전 동일 파일명을 확인하고, 성공 응답과 예상 파일명 및 파일 크기를 확인한 뒤 성공 이력을 저장합니다. 원격 파일 내용 자체를 다운로드하여 비교하지는 않습니다.

```mermaid
flowchart TD
    A[이력 없음] --> B[IN_PROGRESS 기록]
    B --> C[FTP 신규 업로드]
    C -->|성공 확인| D[CONFIRMED]
    C -->|결과 불확실 또는 기존 파일 존재| E[UNCERTAIN]
    D --> F[주문 상태 변경]
    F -->|성공| G[COMPLETED]
    F -->|실패| D
    B -. 재시작 시 미완료 이력 .-> H[자동 재전송 보류]
    E --> H
```

- `IN_PROGRESS`: 전송 시작 기록. 재시작 시 남아 있으면 자동 전송을 보류합니다.
- `CONFIRMED`: FTP 성공 확인. DB 상태 변경 실패 시 FTP 전송 없이 상태 변경을 재시도합니다.
- `UNCERTAIN`: 전송 결과가 불확실하여 확인이 필요한 상태입니다.
- `COMPLETED`: 전송 및 주문 상태 변경 완료입니다.

이력은 `data/receipt-history/<지원자 식별키 SHA-256>/O003.json`과 같은 로컬 JSON 파일에 저장합니다. 임시 파일을 작성하고 디스크 반영을 요청한 뒤 원자적 이동으로 교체합니다. 보류 주문은 배치 제한 적용 전에 제외합니다.

### 8.2 배송 중복 방지

배송 저장 전 지원자 식별키와 주문 ID로 기존 배송 레코드를 조회합니다. 기존 정보가 일치하면 재사용하고, 없으면 신규 저장합니다. 배송 DB 저장 후 주문 상태 변경이 실패해도 다음 실행에서 기존 배송 레코드를 활용할 수 있습니다.

## 9. 검증 결과

### 9.1 샘플 데이터 검증

| 항목 | 실제 확인 건수 |
| --- | ---: |
| 고객 HEADER | 15 |
| 상품 ITEM | 70 |
| 정상 주문 매핑 및 저장 | 63 |
| CUSTOMER_NOT_FOUND | 7 |

고객 정보가 없는 상품은 임의의 고객 정보로 보정하지 않고 매핑 오류로 분리했습니다.

### 9.2 실제 외부 시스템 통합 검증

2026-12-15(KST) 실제 제공 DB 및 FTP 환경에서 확인한 결과입니다.

| 시나리오 | 검증 결과 |
| --- | --- |
| 수동 전체 연계 | O002: FTP 전송 확인, S001 배송 저장, SHIPPED |
| 업무 장애 격리 | O001: FTP 전송 보류 유지, S002 배송 저장, SHIPMENT_SAVED |
| 최초 자동 연계 (21:58:52) | O003: FTP 응답 226, 파일 크기 314 bytes 확인, S003 저장, SHIPPED |
| 재시작 후 자동 연계 (22:01:06) | O004: FTP 응답 226, 파일 크기 317 bytes 확인, S004 저장, SHIPPED |
| 실제 상태 충돌 | O003, O004 모두 조건부 UPDATE 충돌 후 재조회 및 SHIPPED 전환 성공 |
| 재시작 검증 | O001 보류 유지, 기존 완료 주문 재처리 없이 O004 신규 처리 |
| 모니터링 API | 주문 상태·배송 ID·전송 이력·보류 사유 조회 확인 |

### 9.3 전체 배치 검증 결과

2026-12-15(KST) 22:02:45~22:16:37 실행 로그를 분석했습니다. 마지막 배송 연계는 22:05:42, 마지막 정상 영수증 연계는 22:11:04에 완료되었습니다. 프로그램 시작부터 마지막 정상 주문 연계까지 8분 19초가 소요되었습니다.

| 항목 | 최종 실행 로그 기반 집계 |
| --- | ---: |
| 원본 상품 ITEM | 70 |
| 주문 DB 저장 | 63 |
| 배송 DB 연계 | 63 |
| FTP 전송 확인 | 62 |
| 전체 연계 완료(SHIPPED) | 62 |
| 배송만 완료(SHIPMENT_SAVED) | 1 |
| 미처리 주문(RECEIVED) | 0 |
| 회계만 완료(RECEIPT_UPLOADED) | 0 |
| FTP 전송 보류 | 1 |
| CUSTOMER_NOT_FOUND | 7 |

유효 주문 63건 기준 전체 연계 완료율은 98.41%(62/63), 원본 상품 70건 기준은 88.57%(62/70)입니다. 위 수치는 이전 소규모 검증 결과와 최종 배치 로그를 합산한 결과입니다. 2026-12-15 22:21:13(KST) 최종 모니터링 API에서도 주문 DB 63건, 배송 DB 63건, SHIPPED 62건, SHIPMENT_SAVED 1건을 확인했습니다. 두 스케줄러를 비활성화하고 재시작한 상태에서도 DB 집계 및 보류 이력이 유지되었습니다.

최종 배치 설정: 회계 5건, 배송 10건, 각 업무 종료 후 30초 간격으로 재실행.

| 검증 항목 | 회계 | 배송 |
| --- | ---: | ---: |
| 전체 배치 실행 | 23 | 27 |
| 처리 대상이 있는 배치 | 12 | 6 |
| 신규 처리 성공(O005~O063) | 59 | 59 |
| 처리 실패 | 0 | 0 |
| 처리 대상 0건 배치 | 11 | 21 |
| 중복 성공 주문 ID | 0 | 0 |

최종 배치에서 FTP 신규 업로드 확인 59건과 상태 변경 충돌 5건의 복구를 확인했습니다. 처리 대상으로 선택된 주문의 업무 성공률은 각각 100%이며, 사전에 제외된 보류 주문 및 매핑 실패는 이 비율에 포함하지 않습니다.

처리 완료 이후 반복 실행에서도 회계는 `Pending: 1, Held: 1, Target: 0`, 배송은 `Pending: 0, Target: 0, Created: 0`을 기록했습니다. 해당 실행 구간에서 완료 주문의 추가 FTP 업로드나 배송 INSERT는 관찰되지 않았습니다.

O001은 초기 FTP 전송 결과를 확정할 수 없어 `LEGACY_TRANSFER_UNVERIFIED`로 보류합니다. 배송은 완료되었으나 회계 전송 성공을 임의로 가정하거나 자동 재전송하지 않습니다. 기존 실행 환경의 `data/receipt-history/`를 보존해야 하며, 다른 환경에서 기존 DB 데이터를 대상으로 실행할 경우 보류 이력을 안전하게 이전하거나 담당자 확인 후 처리해야 합니다. 확인 전에는 회계 스케줄러를 비활성화합니다.

### 9.4 자동 테스트

```bash
mvn clean test
mvn clean package
```

XML 파싱, 매핑, 복호화, ID 생성, 상태 전이, 스케줄러, 로컬 전송 이력 복구, 오류 저장소, HTTP API 등을 대상으로 테스트를 작성했습니다. 실제 업무 DB를 변경하지 않는 가상 저장소와 임시 디렉터리 기반 테스트를 포함합니다.

2026-12-15 22:25:10(KST) Maven `package` 실행 결과입니다.

| 검증 항목 | 실제 결과 |
| --- | ---: |
| Java 소스 파일 | 72 |
| 테스트 클래스 | 31 |
| 전체 테스트 | 212 |
| 성공 | 212 |
| 실패 / 오류 / 생략 | 0 / 0 / 0 |
| 테스트 통과율 | 100% |
| 빌드 결과 | BUILD SUCCESS |
| 빌드 소요 시간 | 6.483초 |

`target/eai-integration-assignment-1.0-SNAPSHOT.jar` 생성도 확인했습니다. 실행은 IntelliJ의 Main 실행 설정을 기준으로 안내하며, 의존성이 포함된 독립 실행 JAR임을 의미하지 않습니다. 위 측정값은 `package` 실행 로그 기준입니다.

### 9.5 최종 조회 및 로컬 이력 검증

| 검증 항목 | 실제 결과 |
| --- | --- |
| 주문 / 배송 DB 연결 | 모두 available=true |
| 주문 / 배송 DB 건수 | 각각 63건 |
| O063 | SHIPPED / S063 / COMPLETED |
| 보류 주문 | O001 / UNCERTAIN / LEGACY_TRANSFER_UNVERIFIED |
| 로컬 JSON 이력 | 62개 (COMPLETED 61, UNCERTAIN 1) |
| 중복 이력 주문 ID | 0건 |
| 로컬 이력 Git 추적 | 없음 |

O002는 전송 이력 기능 구현 전에 완료되어 별도 JSON 이력이 없습니다. 최종 재시작 시 실행 통계 및 최근 오류는 메모리 초기화로 0건이며, 이를 과거 전체 실행의 오류 건수로 해석하지 않습니다. 성공률은 처리 대상이 없으면 null로 반환됩니다.

## 10. 설계 범위 및 한계

- 단일 JVM 실행을 전제로 합니다. 여러 인스턴스에서의 ID 생성과 전송 이력 갱신을 조정하는 분산 락은 구현하지 않았습니다.
- Oracle DB, FTP, 로컬 이력을 하나의 원자적 트랜잭션으로 처리할 수 없으므로 완전한 Exactly Once를 보장하지 않습니다. 불확실한 전송은 보류하는 정책을 적용합니다.
- FTP 전송 전 연결 오류도 보수적으로 UNCERTAIN이 될 수 있으며, 운영자 확인이 필요합니다. 목록 조회 후 업로드 사이의 경쟁 가능성은 서버의 덮어쓰기 제한과 단일 실행 전제에 의존합니다.
- 로컬 이력은 반드시 보존해야 합니다. 다른 실행 환경으로 이동할 때도 안전하게 이전하며, 이력이 유실된 기존 주문은 먼저 수동 확인해야 합니다. 파일 시스템 장애 및 전원 손실에 대한 완전한 내구성은 보장하지 않습니다.
- 이미 완료된 주문의 반복 업무 실행은 방지하지만 동일 XML POST 요청의 멱등성은 별도 구현하지 않았습니다.
- 최근 오류 API는 모든 시스템 오류를 포함하는 영속적 감사 로그가 아닙니다. 주문 매핑 오류는 주문 API 응답 및 로그에서 확인합니다. 지속적인 일반 실패에 대한 별도 백오프 또는 자동 차단 정책은 구현하지 않았습니다. 새로운 UNCERTAIN 이력이 발생하거나 외부 시스템 오류가 반복되면 실행을 중단하고 원인을 확인해야 합니다.
- 개별 주문 조회는 여러 저장소를 순차 조회하므로 처리 중 일시적인 상태 불일치가 나타날 수 있습니다. 배송 정합성 필드는 레코드 존재 여부를 비교하며 전체 필드 비교 결과를 의미하지 않습니다.
- HTTP 서버는 로컬 검증용이며 외부 공개 서비스에 필요한 인증·인가 및 HTTPS 서버 구성은 범위에 포함하지 않았습니다.

## 11. 보안 및 실행 데이터 관리

- 인증 정보, 지원자 개인정보, 복호화된 접속 정보는 환경변수 또는 실행 중 메모리에서 관리합니다.
- SQL 입력에는 PreparedStatement를 사용하며 XML 파싱 시 외부 엔티티 및 DTD 처리를 제한합니다.
- 로그와 조회 응답에는 접속 비밀번호 및 고객 개인정보 원문을 기록하지 않도록 구성합니다.
- `.env`, 로컬 설정, `data/`, `receipts/`, 로그 및 제공 과제 원본은 Git에 포함하지 않습니다.
- 저장소 접근 권한은 제출 담당자 등 필요한 인원으로 제한합니다.

