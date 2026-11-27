# ReleasePass — giao diện Android XML

Bộ giao diện được dựng trực tiếp trong dự án SmartCard bằng Android Views/XML và Material Components. Tên package hiện tại `com.example.smartcard` được giữ nguyên; tên hiển thị là ReleasePass.

## Chạy và xem thiết kế

Run cấu hình `app` trong Android Studio. Màn hình khởi động là Tổng quan để xem ngay thiết kế. Thanh điều hướng gồm Tổng quan, Yêu cầu, Thẻ, Lịch sử và Thêm.

Đây là bản thiết kế tương tác dùng dữ liệu minh họa, có nhãn trên giao diện. Chưa có login/backend/Card Bridge/runner thực. Các hành động nghiệp vụ không thay đổi dữ liệu, ký, trừ lượt hay cài APK; các màn hình trạng thái thành công là ví dụ tĩnh. Không nhập credential hoặc PIN thật.

Các màn hình của nhiều vai trò được mở để xem trước; đây không phải cơ chế phân quyền của sản phẩm. Khi tích hợp, backend phải xác định quyền và trạng thái, giao diện chỉ phản ánh kết quả được phép.

## Cấu trúc

- `app/src/main/res/layout/activity_main.xml`: khung điều hướng, chọn dự án, tiêu đề, container nội dung và bottom navigation.
- `app/src/main/res/layout/fragment_*.xml`: 39 layout nội dung của Fragment, có thể mở bằng Android Studio Layout Editor.
- `app/src/main/res/values/styles.xml`, `colors.xml`: typography, palette, nút, input và badge dùng chung.
- `app/src/main/res/drawable/ic_lucide_*.xml`: icon Lucide 0.468.0 chuyển sang VectorDrawable. Giấy phép ở `THIRD_PARTY_NOTICES.md`.
- `MainActivity.kt`: Activity chủ, nối bottom navigation với NavController, cập nhật header theo destination và xử lý insets. Navigation Component quản lý lịch sử chuyển màn.
- `ReleasePassFragment.kt`: lớp cơ sở cho binding và tương tác minh họa. Mỗi màn có class Fragment riêng trong `ui/`, được khai báo rõ trong nav graph. Tham chiếu view và PIN được dọn theo vòng đời Fragment.
- `activity_main.xml` dùng `FragmentContainerView` với `android:name="androidx.navigation.fragment.NavHostFragment"`, `app:defaultNavHost="true"` và `app:navGraph="@navigation/nav_graph"`.
- `DesignPreview.kt`: dữ liệu mẫu và bản đồ màn hình; không phải API client. Dữ liệu động dùng `tools:text` trong XML và được bind rõ ràng khi xem bản chạy.

## Phân biệt Activity và Fragment

Có **40 file layout: 1 Activity và 39 layout Fragment**.

- `activity_main.xml` thuộc `MainActivity`, chứa thương hiệu, chọn dự án, tiêu đề, `FragmentContainerView` và bottom navigation.
- `fragment_*.xml` là các nội dung của 39 class Fragment cụ thể: `HomeFragment`, `RequestsFragment`, `CardFragment`… Các class này kế thừa `ReleasePassFragment` để dùng chung tương tác của bản thiết kế.
- Màn đăng nhập hiện cũng là Fragment trong Activity chủ. Không có `LoginActivity` riêng.
- Menu, drawable, màu và style là tài nguyên hỗ trợ, không phải layout Activity/Fragment. Các hộp thoại hiện dùng MaterialAlertDialogBuilder, chưa có file `dialog_*.xml` riêng.

## Navigation Graph

- `app/src/main/res/navigation/nav_graph.xml` là graph chính, chứa 39 destination Fragment và các action theo phạm vi từng graph.
- Năm graph lồng nhau `nav_home`, `nav_requests`, `nav_card`, `nav_history`, `nav_more` khớp ID menu bottom navigation. `setupWithNavController()` đồng bộ tab đang chọn và lưu/khôi phục lịch sử từng tab.
- Login nằm ngoài năm graph tab. `action_enter_workspace` xóa màn đăng nhập và lịch sử cũ khi vào lại workspace.
- Back hệ thống do NavHost xử lý. Nút Back trên header gọi `navigateUp()`. Chọn lại tab hiện tại trở về màn đầu của tab.
- `AppNavigation.kt` ánh xạ lối vào tới destination, graph và action trong XML. Khi lối tắt sang tab khác, NavigationUI chọn/khôi phục tab đích trước, rồi action mở trang chi tiết. Vì vậy màn đầu của tab luôn có trên stack để Back/reselect hoạt động nhất quán.
- Back stack chỉ do NavController/NavigationUI quản lý; Activity không tự lưu danh sách lịch sử. Deep link nhận từ app khác chưa được tích hợp.
- Màn hình bắt đầu vẫn là Tổng quan để xem bản thiết kế. Luồng xác thực thật chưa được tích hợp.
- Dependencies: `androidx.navigation:navigation-fragment` và `navigation-ui` 2.10.2, khai báo qua version catalog.

Tài liệu tham khảo: [Android Navigation releases](https://developer.android.com/jetpack/androidx/releases/navigation), [Multiple back stacks](https://developer.android.com/guide/navigation/backstack/multi-back-stacks), [Navigate to a destination](https://developer.android.com/guide/navigation/use-graph/navigate).

## Danh mục màn hình

| Nhóm | Layout |
| --- | --- |
| Phiên và dự án | `fragment_login`, `fragment_projects`, `fragment_home` |
| Yêu cầu | `fragment_requests`, `fragment_request_form`, `fragment_request_detail` |
| Duyệt | `fragment_comparison`, `fragment_sign`, `fragment_approval_group`, `fragment_verification` |
| Thẻ | `fragment_card`, `fragment_card_auth`, `fragment_profile`, `fragment_photo`, `fragment_change_pin` |
| Biên nhận | `fragment_receipts`, `fragment_receipt_detail`, `fragment_archives` |
| Hạn mức | `fragment_quota`, `fragment_quota_claim`, `fragment_quota_history` |
| APK | `fragment_artifacts`, `fragment_upload` |
| Triển khai | `fragment_deployments`, `fragment_prepare`, `fragment_deployment_detail`, `fragment_rollback` |
| Lịch sử và công cụ | `fragment_history`, `fragment_more`, `fragment_connection`, `fragment_ui_states` |
| Quản trị | `fragment_admin`, `fragment_members`, `fragment_admin_cards`, `fragment_enrollment`, `fragment_admin_grant`, `fragment_policy`, `fragment_release_control`, `fragment_audit` |

## Toàn bộ layout sau đổi tên

| Layout | Màn hình | Nội dung |
| --- | --- | --- |
| `activity_main.xml` | Activity chủ | Khung điều hướng và FragmentContainerView. |
| `fragment_login.xml` | Đăng nhập | Bố cục tài khoản, mật khẩu và vào bản xem trước. |
| `fragment_projects.xml` | Chọn dự án | Dự án được truy cập và vai trò minh họa. |
| `fragment_home.xml` | Tổng quan | Việc cần duyệt, hạn mức, thẻ và hoạt động gần đây. |
| `fragment_requests.xml` | Danh sách yêu cầu | Lọc tất cả/của tôi/chờ duyệt và mở chi tiết. |
| `fragment_request_form.xml` | Tạo yêu cầu | APK, môi trường, thiết bị, người duyệt và lý do. |
| `fragment_request_detail.xml` | Chi tiết yêu cầu | Trạng thái, revision, đích, hash và các hành động duyệt. |
| `fragment_comparison.xml` | So sánh APK | Bản nền/bản mới, certificate và quyền Android thêm/bớt. |
| `fragment_sign.xml` | Xác nhận ký | Nội dung bất biến, hạn mức và xác nhận trước khi kết nối thẻ. |
| `fragment_approval_group.xml` | Nhóm phê duyệt | Tiến độ, người được giao và điều kiện đủ nhóm. |
| `fragment_verification.xml` | Kiểm chứng | Tách chữ ký, hash, descriptor, quorum và hiệu lực quyền cài. |
| `fragment_card.xml` | Thẻ của tôi | Chủ thẻ, trạng thái kết nối và lối vào công cụ thẻ. |
| `fragment_card_auth.xml` | Xác thực thẻ | Form PIN và hướng dẫn xác thực đúng chủ thẻ. |
| `fragment_profile.xml` | Hồ sơ người duyệt | Thông tin nhân viên, chỉnh sửa liên hệ, ảnh và đồng bộ. |
| `fragment_photo.xml` | Ảnh hồ sơ | Bố cục chọn/chụp ảnh, giới hạn và giải thích upload. |
| `fragment_change_pin.xml` | Đổi PIN | PIN hiện tại, PIN mới và xác nhận. |
| `fragment_receipts.xml` | Biên nhận trên thẻ | Lô hiện tại, sức chứa, counter và archive. |
| `fragment_receipt_detail.xml` | Chi tiết biên nhận | Request, hash, counter, challengeId và sao chép bằng chứng. |
| `fragment_archives.xml` | Lịch sử archive | Các lô trên thẻ hiện tại và thẻ cũ. |
| `fragment_quota.xml` | Hạn mức ký | Số dư, thời điểm sync, khoản cấp chờ nhận. |
| `fragment_quota_claim.xml` | Nhận hạn mức | Người cấp, số lượt, thẻ đích và xác nhận nhận. |
| `fragment_quota_history.xml` | Lịch sử hạn mức | Giao dịch cấp/sử dụng và số dư trước/sau. |
| `fragment_artifacts.xml` | Kho APK | Các phiên bản APK và bản đang cài/đề nghị. |
| `fragment_upload.xml` | Upload APK | Bố cục chọn file và giới hạn dung lượng. |
| `fragment_deployments.xml` | Danh sách triển khai | Job sẵn sàng, thành công hoặc cần đối soát. |
| `fragment_prepare.xml` | Chuẩn bị triển khai | APK, thiết bị, phê duyệt và runner. |
| `fragment_deployment_detail.xml` | Chi tiết triển khai | Các mốc xử lý, kết quả và đối soát cùng job. |
| `fragment_rollback.xml` | Quay lại bản trước | Bản hiện tại/bản đích, lý do và người duyệt. |
| `fragment_history.xml` | Lịch sử hoạt động | Các lần triển khai, ký và archive. |
| `fragment_more.xml` | Thêm | Công cụ, tài khoản, quản trị và kết nối. |
| `fragment_connection.xml` | Kết nối lab | Backend URL, bridge URL và trạng thái pairing. |
| `fragment_ui_states.xml` | Trạng thái giao diện | Các ca lỗi, chờ đối soát, freeze, UNKNOWN và nâng cấp. |
| `fragment_admin.xml` | Quản trị | Điều hướng vào các công cụ Admin. |
| `fragment_members.xml` | Thành viên dự án | Người dùng và vai trò minh họa. |
| `fragment_admin_cards.xml` | Quản lý thẻ | Registry, trạng thái, cấp mới và thao tác thu hồi. |
| `fragment_enrollment.xml` | Cấp thẻ | Chủ thẻ, mã nhân viên và hồ sơ ban đầu. |
| `fragment_admin_grant.xml` | Cấp hạn mức | Owner, CardId, số lượt, lý do và hạn nhận. |
| `fragment_policy.xml` | Chính sách phát hành | Môi trường, số người duyệt và phiên bản chính sách. |
| `fragment_release_control.xml` | Kiểm soát phát hành | Trạng thái dự án, lý do và xác nhận khóa. |
| `fragment_audit.xml` | Audit | Người thao tác, thay đổi và thời điểm minh họa. |

## Nguyên tắc thiết kế

- Nền sáng trung tính, navy cho vùng nhận diện và teal cho hành động chính; bổ sung amber/violet/red cho trạng thái có nhãn chữ.
- Kích thước vùng chữ theo nội dung; form và trang chi tiết cuộn được. Không đặt chiều cao cố định cho TextView.
- Activity xử lý system bars/cutout/IME. Khi bàn phím mở, ẩn header và bottom navigation để ưu tiên form. Chế độ ngang ẩn hàng thương hiệu để tăng không gian nội dung.
- Palette sáng dùng nhất quán cả khi hệ thống ở dark mode; chưa có một bản thiết kế dark riêng.
- Giá trị hash/ID dùng monospace, không mang ý nghĩa bí mật. PIN không được lưu trong saved state; trường PIN/mật khẩu được xóa khi rời màn hình hoặc app xuống nền.
- Xem so sánh và xác nhận trước khi tới ký chỉ là tương tác UI. Backend vẫn phải kiểm tra comparison/revision/quyền khi tích hợp.
- Trạng thái thẻ đã ký, backend chấp nhận và runner cài thành công là ba mốc khác nhau.

## Luồng xem trước

1. Tổng quan → Xem yêu cầu cần duyệt → yêu cầu đầu → Xem và ký duyệt → xác nhận đã xem so sánh → Tiếp tục → xác nhận nội dung → kết nối thẻ.
2. Thẻ → Hồ sơ / Đổi PIN / Biên nhận / Hạn mức. Cuộn cuối trang Thẻ để xem bố cục nhập PIN.
3. Thêm → Kho APK / Triển khai / Quản trị / Kết nối lab.
4. Thêm → Trạng thái giao diện để xem empty, sai PIN, hết hạn PIN, rút thẻ, đối soát, freeze, UNKNOWN và nâng cấp thẻ.

## Phạm vi còn lại khi tích hợp

Các form chọn ảnh/APK, cấp thẻ, quản trị, runner và mutation hiện là bố cục cùng thông báo minh họa. Chưa có picker hoàn chỉnh, dữ liệu phân trang, thông báo/deep link hoặc thực thi nghiệp vụ.

Ảnh/chức vụ trên thẻ, hạn mức, comparison/verification mở rộng, duyệt hai người và freeze phụ thuộc hợp đồng backend/bridge/applet mới trong spec. Không suy luận tính năng được hỗ trợ từ bộ giao diện này.

## Kiểm chứng

- Build app và APK instrumentation bằng Gradle/JBR của Android Studio.
- `NavigationGraphTest`: đi qua đủ 39 destination bằng điều hướng thực, kiểm tra action và lối tắt chéo tab, kiểm tra năm tab, xác nhận so sánh trước ký, khôi phục sau recreate, không giữ PIN, lịch sử riêng từng tab/reselect, lối tắt vào thẳng trang chi tiết và xóa lịch sử khi vào workspace từ đăng nhập.
- Ảnh chụp giao diện thực tế ở `docs/previews/`; kết quả instrumentation ở `instrumentation.txt`.
- Android lint kiểm tra tài nguyên và tương thích API. Một số cảnh báo typography áp dụng nhầm cho ID có dấu gạch nối; chúng được giữ đúng dữ liệu.

Các kiểm tra này xác nhận bộ giao diện, không xác nhận E2E Java Card/backend hoặc bảo mật nghiệp vụ.
