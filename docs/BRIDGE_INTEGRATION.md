# Card Bridge và luồng ký Android

## Thành phần còn cần chạy ngoài Android

```text
ReleasePass Android → HTTP Card Bridge trên máy tính → PC/SC + Oracle Simulator + applet
       │                        │
       └────── backend ─────────┘
```

Backend quản lý tài khoản, dự án, yêu cầu/challenge và kiểm tra chữ ký. Card Bridge là chương trình giữ đầu đọc, gửi APDU tới thẻ rồi nộp kết quả. Private key ở applet. `tools/card_sim` của dự án web/backend là CLI phát triển, không phải HTTP Bridge để Android gọi.

Trong workspace hiện chưa có mã nguồn/OpenAPI hoặc một tiến trình Card Bridge đã xác nhận hoạt động. Phần Android đã có adapter cho các endpoint/flag được ghi trong tài liệu `APP_ARCHITECTURE.md` tại Downloads. Cần đối chiếu adapter này với phần mềm Bridge thực; không coi fixture là Bridge sản phẩm hay mô phỏng Oracle.

## Cấu hình trên app

Chọn `liveDebug`, đăng nhập Approver có membership dự án, mở Thẻ hoặc màn Ký. Chọn thẻ đăng ký của chính mình, nhập URL Bridge, tên đầu đọc trên máy tính và mã pairing do Bridge cấp. Tên đầu đọc hiện nhập trực tiếp; chưa tích hợp danh sách `/readers` vì chưa có schema phản hồi thật.

Mặc định URL là `http://127.0.0.1:8765`. Với URL này, cần ADB reverse trên đúng emulator:

```sh
adb -s <emulator-serial> reverse tcp:8765 tcp:8765
```

Lệnh chạy bên ngoài app; app không chạy ADB. Có thể dùng `10.0.2.2:8765` trong Debug nếu Bridge cho phép Host đó. Không mở cổng Bridge công khai. Client chỉ cho endpoint loopback `127.0.0.1`, `localhost`, `10.0.2.2`; HTTP chỉ trong Debug. Bản Release cần thiết kế đường kết nối HTTPS phù hợp, không tự bật cleartext.

## Phần hợp đồng client đang dùng

| API | Body/flag được sử dụng |
| --- | --- |
| `GET /health` | Chỉ kiểm tra HTTP thành công; không suy ra có thẻ |
| `POST /connect` | `{reader}`; không suy ra PIN đã xác thực từ phản hồi connect |
| `GET /session` | Boolean `backend_authenticated` |
| `GET /capabilities` | Boolean `quota_supported`; 404 có nghĩa chưa chứng minh hỗ trợ quota |
| `POST /verify-pin` | `{pin}`; Boolean `verified`, đọc `pin_change_required` khi có; kiểm tra lại `/session` |
| `POST /disconnect` | Thả phiên Bridge; app luôn bỏ cấu hình phiên cục bộ sau thao tác |
| `POST /decisions/sign` | `{challenge_id,pin}`; Boolean `backend_accepted` |

Ngoại trừ health, gửi **Bearer token của chính phiên Android tạo challenge** và `X-Bridge-Token` pairing. Không chuyển token web sang app. Pairing và PIN không ghi xuống đĩa, không nằm trong state hiển thị hoặc log.

Các cấu trúc info/thẻ/receipt chưa được đoán. Thẻ hiển thị là registry backend của owner, tách với trạng thái xác thực Bridge; Bridge/backend vẫn phải đối chiếu thẻ vật lý trước khi ký. Cờ thiếu/sai cấu trúc không được dùng để báo đã xác thực hay ký thành công. Bridge cũ không chứng minh quota support không được ký RELEASE/ROLLBACK với backend mới; luồng hủy không dùng quota.

## Quyết định và khôi phục

1. Đọc bản so sánh hiện hành và xác nhận theo đúng request/revision/version/baseline/hash.
2. Kết nối Bridge, xác thực PIN và tải lại registry để nhận key version sau rollover nếu có.
3. Tạo challenge bằng API backend phù hợp v1/v2; đối chiếu hash canonical và ràng buộc nội dung.
4. Người dùng xác nhận descriptor và nhập PIN cho quyết định. Gửi đúng một lần tới Bridge. App không gửi APDU, ký thay thẻ hoặc tự giảm số dư.
5. Đọc lại challenge/approval từ backend trước khi báo đã ghi nhận. Quorum/hiệu lực/quyền triển khai đọc riêng ở Verification.

Nếu mất phản hồi, giữ challenge gốc và khóa ký tiếp; nút Kiểm tra kết quả chỉ đọc backend. Journal trong RAM giữ payload qua xoay màn/điều hướng; giai đoạn 6 có thêm metadata journal mã hóa qua process death và đăng nhập lại. Nếu backend chưa nhận chữ ký, cần Bridge đọc/nộp receipt gốc; phần `/receipts` và `/decisions/complete` đang chờ schema Bridge thật, chưa được gọi từ Android. Sau process death/đăng nhập lại không tự tái sử dụng challenge phiên cũ.

## Cần đối chiếu khi có Bridge

- Schema `/readers`, `/session` info/owner/cardId, capabilities và các version thực tế.
- Receipt gắn cardId/challengeId/descriptorHash/counter, index trong lô hiện tại, kết quả complete/reconcile/archive.
- Schema lỗi và số retries PIN; hiện app không đoán số lần còn lại.
- Quy trình PIN đổi/hết hạn, reset/removal, rollover, quota và thứ tự APDU nguyên tử.
- Thử thật với backend PostgreSQL, Bridge, Oracle/appet, hai người duyệt, freeze, mất kết nối và restart. Không thay private key bằng khóa trong APK để vượt bước này.

Các test `LiveApprovalFlowTest` dùng HTTP fixture cho những flag tối thiểu ở bảng trên; không chạy PC/SC, applet, AES/PIN trên thẻ hoặc ECDSA thực. Golden vector canonical JSON được đối chiếu với cách chuẩn hóa của backend Python; đó không phải kiểm thử phần cứng.

## Hạn mức: phần Android đã có và ranh giới Bridge

Android Live đã gọi API backend để đọc số dư, ledger riêng, khoản cấp và cho Admin tạo/hủy khoản cấp (giai đoạn 4). Các API này không cần giả lập thẻ hoặc PIN; tạo pending grant không cộng lượt.

Nhận khoản cấp lên thẻ vẫn cần Bridge thực: ticket claim từ backend, thao tác Oracle/appet nguyên tử, receipt gắn đúng grant/card/operation và nộp complete/đối soát. Hợp đồng Bridge/APDU chưa có trong workspace; schema backend đã được đối chiếu. Giai đoạn 7 Android đã gọi `/quota-grants/{id}/claim` và `/complete` theo schema backend thực, xuất ticket và nhập receipt gốc thủ công. Android không nhận hộ bằng quyền Admin hoặc tạo receipt/chữ ký. Phần đọc số dư luôn dùng dữ liệu backend trả về, không cộng tạm trên UI.

## Client triển khai dành cho Operator

`HttpDeploymentRunner` độc lập với phiên thẻ Approver. Operator không cần PIN hoặc đăng nhập role Approver để chạy. Sau backend prepare, app gửi `POST /deployments/{deployment_id}/run` với body rỗng, Bearer login và `X-Bridge-Token` pairing tới Bridge loopback. Runner token chỉ nằm trên laptop. App không gọi `/runner/jobs/*`, không commit/report hộ runner và không cài APK bằng ADB.

Trước run, Android đọc lại job/quyền preparer, nhóm duyệt, verification, runner binding và freeze; backend/runner vẫn phải kiểm tra tại commit. Chỉ từ chối pairing/PIN rõ ràng mới bỏ chặn để sửa. Lỗi 401/403/422 chung có thể xảy ra sau thao tác thẻ/runner, nên journal bền không tự xóa chỉ từ HTTP status. Run không được retry tự động; journal trong bộ nhớ chặn gửi lại cùng job qua recreate/điều hướng trong phiên, kể cả lúc backend còn PREPARED. Kết quả đọc từ backend, không từ body phản hồi run. `UNKNOWN` cần runner đối soát cùng job; hiện không đoán API reconcile hoặc gọi lại run để bù.

Hợp đồng endpoint run có trong tài liệu gốc, nhưng chưa có mã nguồn/schema Bridge HTTP thực trong workspace. Test Android dùng HTTP fixture cho body/header/một lần gửi và thay đổi trạng thái từ backend; chưa chứng minh tương thích với Bridge/runner thật hoặc cài APK lên emulator mục tiêu.

## Giai đoạn 6: PIN và khôi phục bền

Android có client `/change-pin` với body cũ `{old_pin,new_pin}`, một lần gửi, không retry PIN, không yêu cầu quota. Chỉ báo hệ thống ghi nhận sau khi đọc lại đúng CardId/owner và version/pin_changed_at tăng so với baseline. Phiên Bridge được bỏ để kết nối lại. Không suy ra kết quả từ body Bridge không có schema đã xác nhận.

Journal AES-GCM/Android Keystore lưu tham chiếu trước network, không lưu PIN, token, pairing hoặc body. Sau process death phải đăng nhập lại đúng tài khoản/backend URL. Với quyết định cũ, GET challenge vẫn ràng buộc session gốc; app tra `/release-requests/{id}/approvals` và đối chiếu descriptor hash để nhận diện kết quả đã được backend ghi nhận. Nếu chưa có bằng chứng, giữ chờ và cần Bridge nộp receipt gốc, không tạo chữ ký mới để bù. Run được theo dõi theo job/request, PIN theo card/version/pin_changed_at. Các lệnh này không có nút bỏ qua khi chưa rõ kết quả.

Biên nhận đọc từ backend là các bản đã archive; chưa phải đọc lô còn trên thẻ hoặc ACK giải phóng. Profile/ảnh Live cập nhật backend riêng, không báo đồng bộ vào applet. Giai đoạn 7 đã nối phần backend enrollment/claim/complete/archive/reconcile bằng bàn giao tệp bằng chứng thật. Tự động personalize, thao tác quota, profile/photo và đọc/ACK receipt trên thẻ vẫn cần hợp đồng Bridge thực. Giai đoạn 6 không chạy test UI hoặc PC/SC/Oracle/runner thực; chỉ build, lint và unit test.

## Bàn giao bằng chứng backend — giai đoạn 7

Vào **Công cụ phát hành**. Chọn đúng thẻ/grant/đối tượng, xuất ticket hoặc challenge qua SAF nếu cần, dùng Bridge/app­let thực tạo bằng chứng, chọn JSON đã ký rồi xác nhận nộp. Không có nút sinh proof hoặc nhập PIN/private key ở các công cụ này. Tệp được đọc tối đa 64 KiB; các counter/balance bắt buộc là chuỗi thập phân uint64 (0..18446744073709551615), phiên bản là số nguyên dương. Mọi trường ngoài schema đều bị từ chối; máy chủ xác minh ECC và binding, client chỉ kiểm hình dạng/binding công khai.

| Công cụ / API backend | Đối tượng và JSON đầu vào |
| --- | --- |
| `POST /cards/enrollments` | Admin chọn user active và `key_validity_days`, `pin_validity_days` 1..365. Xuất nguyên `{id,user_id,card_id,nonce,expires_at}` do backend trả; TTL hiện tại 300 giây. |
| `POST /cards/enrollments/{id}/complete` | Cùng Admin, nhập `{"public_key_hex":"04…","proof_signature_hex":"…"}`; public key uncompressed 130 ký tự hex, chữ ký nonce từ thẻ. Cần giữ mã enrollment gốc; backend không có GET để khôi phục nonce đã mất. |
| `POST /quota-grants/{id}/claim` | Owner chọn grant; Android gửi `{card_id}`. Xuất envelope `{ticket,ticket_hash,ticket_signature_hex,ticket_public_key_hex}`; đối chiếu canonical hash và grant/card/owner/amount. Không phát sinh lần nhận mới khi backend trả ticket đã CLAIMING. |
| `POST /quota-grants/{id}/complete` | Owner, `{"card_id":"…","key_version":1,"sign_counter":"…","signature_hex":"…","operation_id":"…","balance_before":"…","balance_after":"…"}`. Operation phải khớp grant đã tải lại; server kiểm chữ ký, hiệu lực ticket và tăng số dư đúng lượng. |
| `POST /signing-challenges/{id}/complete` | Approver của release, cùng phiên đăng nhập tạo challenge. `{"sign_counter":"…","signature_hex":"…","quota_receipt":{…}}`; `quota_receipt` có thể null trong trường hợp backend cho phép. Receipt là BalanceReceipt ở hàng kế, operation_id=challenge và counter khớp chữ ký ngoài. |
| `POST /signing-challenges/{id}/quota-reconcile` | Owner, có thể đăng nhập lại. BalanceReceipt: `{"key_version":1,"sign_counter":"…","signature_hex":"…","operation_id":"…","balance_before":"…","balance_after":"…"}`. Không truy cập challenge bằng session cũ để vượt ràng buộc đăng nhập; gửi receipt gốc, server quyết định. |
| `POST /cards/{id}/pin-events` | Owner, `{"key_version":1,"sign_counter":"…","signature_hex":"…"}` cho sự kiện PIN đã được thẻ ký. Không chứa PIN và không đổi PIN vật lý từ công cụ này. |
| `POST /cards/{id}/revocation-sync` | Admin, `{"expected_version":1,"key_version":1,"signature_hex":"…"}` cho sự kiện thu hồi chính xác trên thẻ REVOKED. Chỉ đánh dấu đồng bộ sau server chấp nhận. |
| `POST /cards/{id}/receipt-archives` | Owner, `{"receipts":[{"key_version":1,"sign_counter":"…","signature_hex":"…","descriptor_hash":"…"}]}`; 1..32 receipt, descriptor hash 64 hex. Chỉ lưu backend; không ACK/free memory trên thẻ. |

Dấu `…` trong bảng là mô tả trường, không phải dữ liệu thử hợp lệ. Chữ ký hex phải dài 8..80 byte theo schema backend. Không thêm PIN, token, password, khóa riêng hoặc file cấu hình runner vào tệp bằng chứng. Nộp proof cấp thẻ/quota/PIN/thu hồi thất bại không được biến thành trạng thái thành công phía client.

Khi complete được chấp nhận, ứng dụng đọc lại dữ liệu liên quan. Journal bền và nhắc trong RAM của lượt ký được giải quyết từ transaction `APPROVAL_SPENT/RECONCILED` khớp owner/operation. UI thông báo rõ đối soát lượt đã tiêu chưa tạo phê duyệt; không gọi sign lần nữa. Muốn ký mới phải tải lại/xem lại yêu cầu và xác nhận mới. Hoàn tất quyết định vẫn phải dùng phiên đăng nhập tạo challenge; không nhập token phiên web hoặc tái dùng token đã hết hạn.

Bước bàn giao tệp làm các API backend khả dụng từ Android trong khi chưa có Bridge tự động; chưa chứng minh thẻ có thể tạo mọi loại bằng chứng với applet hiện tại. Tạo proof/APDU/ACK và cài emulator thực phải được kiểm chứng cùng Bridge/runner thật.
