# ReleasePass — giao diện Android XML

Bộ giao diện được dựng trực tiếp trong dự án SmartCard bằng Android Views/XML và Material Components. Tên package hiện tại `com.example.smartcard` được giữ nguyên; tên hiển thị là ReleasePass.

## Chạy và xem thiết kế

Chọn `previewDebug` trong Build Variants rồi Run cấu hình `app` trong Android Studio để xem bộ thiết kế. Màn hình khởi động là Tổng quan. Thanh điều hướng gồm Tổng quan, Yêu cầu, Thẻ, Lịch sử và Thêm.

Biến thể Preview là bản thiết kế tương tác dùng dữ liệu minh họa. Nội dung giao diện dùng nhãn dành cho người dùng; ghi chú phát triển được giữ trong tài liệu này. Preview chưa có login/backend/Card Bridge/runner thực. Các hành động nghiệp vụ không thay đổi dữ liệu, ký, trừ lượt hay cài APK; các màn hình trạng thái thành công là ví dụ tĩnh. Không nhập credential hoặc PIN thật vào Preview.

Biến thể `liveDebug` đã dùng MVVM + Repository cho đăng nhập, tài khoản/vai trò, dự án, kho/upload APK, yêu cầu phát hành, so sánh/kiểm chứng và client ký qua Card Bridge. Luồng Live bắt đầu ở Đăng nhập → Chọn dự án → workspace tài khoản/dự án. Live mở thêm kho APK, danh sách/form/chi tiết yêu cầu và các thao tác lưu nháp/gửi/rút/từ chối/gửi lại. Live có triển khai/lịch sử/rollback qua `DeploymentViewModel`, mở tab Lịch sử và tách prepare khỏi run. Live có hạn mức/ledger riêng theo chủ thẻ, danh sách khoản cấp, tạo/hủy khoản cấp dành cho Admin và lối vào khi chưa có dự án. Live cũng có nhóm phê duyệt, tab thẻ/nhập PIN và luồng challenge/Bridge; chưa kiểm chứng với Bridge/Oracle thực. Các số liệu và nghiệp vụ mẫu được tách khỏi Live. Chi tiết phạm vi, cấu hình server và kiểm thử ở [ANDROID_IMPLEMENTATION.md](ANDROID_IMPLEMENTATION.md).

Trong Preview, các màn hình của nhiều vai trò được mở để xem trước; đây không phải cơ chế phân quyền của sản phẩm. Live lấy membership từ `/me`, kiểm tra dự án và giới hạn màn đã tích hợp; backend vẫn phải xác định quyền của từng request.

## Cấu trúc

- `app/src/main/res/layout/activity_main.xml`: khung điều hướng, chọn dự án, tiêu đề, container nội dung và bottom navigation.
- `app/src/main/res/layout/fragment_*.xml`: 41 layout nội dung Fragment (màn khôi phục Live dùng layout chung), trong đó 16 màn danh sách dùng RecyclerView và các màn form/chi tiết dùng layout cuộn thông thường.
- `app/src/main/res/values/styles.xml`, `colors.xml`: typography, palette, nút, input và badge dùng chung.
- `app/src/main/res/drawable/ic_lucide_*.xml`: icon Lucide 0.468.0 chuyển sang VectorDrawable. Giấy phép ở `THIRD_PARTY_NOTICES.md`.
- `MainActivity.kt`: Activity chủ, nối bottom navigation với NavController, cập nhật header theo destination và xử lý insets. Navigation Component quản lý lịch sử chuyển màn.
- `ReleasePassFragment.kt`: lớp cơ sở cho binding và tương tác minh họa. Mỗi màn có class Fragment riêng trong `ui/`, được khai báo rõ trong nav graph. Tham chiếu view và PIN được dọn theo vòng đời Fragment.
- `activity_main.xml` dùng `FragmentContainerView` với `android:name="androidx.navigation.fragment.NavHostFragment"`, `app:defaultNavHost="true"` và `app:navGraph="@navigation/nav_graph"`.
- `DesignPreview.kt`: dữ liệu mẫu và bản đồ màn hình; không phải API client. Dữ liệu động dùng `tools:text` trong XML và được bind rõ ràng khi xem bản chạy.

## Phân biệt Activity và Fragment

Có **105 file layout: 1 Activity, 41 layout Fragment, 26 item/header/footer, 8 bottom sheet, 26 view dùng chung/Live và 3 dialog**. Nav Graph có 43 destination Fragment; `RecoveryFragment` dùng chung `view_live_account_list` nên không có layout `fragment_recovery` riêng. `BackendToolsFragment` dùng `view_live_backend_tools`, danh mục/đối tượng qua RecyclerView, có biểu mẫu xác nhận và SAF nhập/xuất tệp. Các file `item_*.xml` là phần tử tái sử dụng trong danh sách.

- `activity_main.xml` thuộc `MainActivity`, chứa thương hiệu, chọn dự án, tiêu đề, `FragmentContainerView` và bottom navigation.
- `fragment_*.xml` là các nội dung của 41 class Fragment cũ: `HomeFragment`, `RequestsFragment`, `CardFragment`… Phần lớn class kế thừa `ReleasePassFragment` để dùng chung tương tác Preview. `LoginFragment` và `ProjectsFragment` trực tiếp kế thừa Fragment và bind ViewModel trong Live. Home/Thêm Live dùng `view_live_workspace`; Projects Live dùng `view_live_projects`.
- Màn đăng nhập hiện cũng là Fragment trong Activity chủ. Không có `LoginActivity` riêng.
- Menu, drawable, màu và style là tài nguyên hỗ trợ, không phải layout Activity/Fragment. Các hộp thoại dùng MaterialAlertDialogBuilder; Live có `dialog_release_reason.xml` cho lý do từ chối.

## Navigation Graph

- `app/src/main/res/navigation/nav_graph.xml` là graph chính, chứa 43 destination Fragment và các action theo phạm vi từng graph.
- Năm graph lồng nhau `nav_home`, `nav_requests`, `nav_card`, `nav_history`, `nav_more` khớp ID menu bottom navigation. `setupWithNavController()` đồng bộ tab đang chọn và lưu/khôi phục lịch sử từng tab.
- Login nằm ngoài năm graph tab. `action_enter_workspace` xóa màn đăng nhập và lịch sử cũ khi vào lại workspace.
- Back hệ thống do NavHost xử lý. Nút Back trên header gọi `navigateUp()`. Chọn lại tab hiện tại trở về màn đầu của tab.
- `AppNavigation.kt` ánh xạ lối vào tới destination, graph và action trong XML. Khi lối tắt sang tab khác, NavigationUI chọn/khôi phục tab đích trước, rồi action mở trang chi tiết. Vì vậy màn đầu của tab luôn có trên stack để Back/reselect hoạt động nhất quán.
- Live có ngoại lệ cho hạn mức theo tài khoản: vào màn bằng scoped action trong graph, bỏ trang đầu tab nếu người dùng không có quyền mở tab hoặc chưa chọn dự án. Không bắt buộc vai trò Approver để xem hạn mức của chính mình.
- Back stack chỉ do NavController/NavigationUI quản lý; Activity không tự lưu danh sách lịch sử. Deep link nhận từ app khác chưa được tích hợp.
- Preview bắt đầu ở Tổng quan. Live kiểm tra phiên và chọn dự án trước khi mở workspace; đăng xuất/hết phiên xóa stack riêng tư và quay về Đăng nhập.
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
| Quản trị | `fragment_card_detail`, `fragment_quota_grants`, `fragment_admin`, `fragment_members`, `fragment_admin_cards`, `fragment_enrollment`, `fragment_admin_grant`, `fragment_policy`, `fragment_release_control`, `fragment_audit` |

## Toàn bộ layout sau đổi tên

| Layout | Màn hình | Nội dung |
| --- | --- | --- |
| `activity_main.xml` | Activity chủ | Khung điều hướng và FragmentContainerView. |
| `fragment_login.xml` | Đăng nhập | Live có địa chỉ máy chủ, tài khoản, mật khẩu và trạng thái API. Preview chỉ chuyển màn. |
| `fragment_projects.xml` | Chọn dự án | Danh sách mẫu trong Preview; Live dùng `view_live_projects` với dữ liệu Repository. |
| `fragment_home.xml` | Tổng quan | Việc cần duyệt, hạn mức, thẻ và hoạt động gần đây. |
| `fragment_requests.xml` | Danh sách yêu cầu | Lọc tất cả/của tôi/chờ duyệt và mở chi tiết. |
| `fragment_request_form.xml` | Tạo/sửa yêu cầu | APK, môi trường, thiết bị và người duyệt chọn bằng bottom sheet; lý do và kiểm tra trước gửi. |
| `fragment_request_detail.xml` | Chi tiết yêu cầu | Thông tin, tiến độ duyệt, điều kiện triển khai và nhóm hành động theo trạng thái mẫu. |
| `fragment_comparison.xml` | So sánh APK | Bản nền/bản mới, certificate và quyền Android thêm/bớt. |
| `fragment_sign.xml` | Ký / hủy duyệt | Giữ yêu cầu, nội dung, hạn mức; PIN, lý do hủy, xác nhận và trạng thái kết nối. |
| `fragment_approval_group.xml` | Nhóm phê duyệt | Tiến độ, người được giao và điều kiện đủ nhóm. |
| `fragment_verification.xml` | Kiểm chứng | Tách chữ ký, hash, descriptor, quorum và hiệu lực quyền cài. |
| `fragment_card.xml` | Thẻ của tôi | Chủ thẻ, trạng thái kết nối và lối vào công cụ thẻ. |
| `fragment_card_auth.xml` | Xác thực thẻ | Form nhập PIN để xác thực thẻ. |
| `fragment_profile.xml` | Hồ sơ người duyệt | Thông tin nhân viên, chỉnh sửa liên hệ, ảnh và đồng bộ. |
| `fragment_photo.xml` | Ảnh hồ sơ | Chọn/chụp ảnh và giới hạn tệp. |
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
| `fragment_prepare.xml` | Chuẩn bị triển khai | Điều kiện, APK, thiết bị, người thực hiện, chọn runner và xác nhận. |
| `fragment_deployment_detail.xml` | Chi tiết triển khai | Các mốc xử lý, kết quả và đối soát cùng job. |
| `fragment_rollback.xml` | Quay lại bản trước | Bản hiện tại/bản đích, lý do và người duyệt. |
| `fragment_history.xml` | Lịch sử hoạt động | Các lần triển khai, ký và archive. |
| `fragment_more.xml` | Thêm | Công cụ, tài khoản, quản trị và kết nối. |
| `fragment_connection.xml` | Kết nối | Máy chủ, dịch vụ thẻ và trạng thái ghép nối. |
| `fragment_ui_states.xml` | Trạng thái giao diện | Các ca lỗi, chờ đối soát, freeze, UNKNOWN và nâng cấp. |
| `fragment_admin.xml` | Quản trị | Công cụ Admin và thiết lập tài khoản, dự án, môi trường, thiết bị, runner. |
| `fragment_card_detail.xml` | Chi tiết thẻ quản trị | Trạng thái, chủ thẻ, hạn PIN, thu hồi, đồng bộ thu hồi và chính sách thẻ. |
| `fragment_quota_grants.xml` | Khoản cấp lượt ký | Các khoản chờ nhận/đã nhận/hết hạn và lối vào cấp mới. |
| `fragment_members.xml` | Thành viên dự án | Người dùng và vai trò minh họa. |
| `fragment_admin_cards.xml` | Quản lý thẻ | Registry, trạng thái, cấp mới và thao tác thu hồi. |
| `fragment_enrollment.xml` | Cấp thẻ | Chủ thẻ, mã nhân viên và hồ sơ ban đầu. |
| `fragment_admin_grant.xml` | Cấp hạn mức | Owner, CardId, số lượt, lý do và hạn nhận. |
| `fragment_policy.xml` | Chính sách phát hành | Môi trường, số người duyệt và phiên bản chính sách. |
| `fragment_release_control.xml` | Kiểm soát phát hành | Trạng thái dự án, lý do và xác nhận khóa. |
| `fragment_audit.xml` | Audit | Người thao tác, thay đổi và thời điểm minh họa. |

## Danh sách dùng RecyclerView

Các màn danh sách có một RecyclerView làm vùng cuộn chính, không đặt RecyclerView `wrap_content` trong NestedScrollView. Header/footer và phần dữ liệu được ghép bằng ConcatAdapter; dữ liệu lặp lại được bind bằng ListAdapter và DiffUtil.

| Fragment | Danh sách |
| --- | --- |
| `fragment_home.xml` | Yêu cầu cần xử lý và hoạt động gần đây |
| `fragment_projects.xml` | Các dự án |
| `fragment_requests.xml` | Yêu cầu theo bộ lọc |
| `fragment_artifacts.xml` | Các phiên bản APK |
| `fragment_deployments.xml` | Các job triển khai |
| `fragment_history.xml` | Hoạt động dự án |
| `fragment_archives.xml` | Các lô archive |
| `fragment_receipts.xml` | Biên nhận trên thẻ |
| `fragment_quota.xml` | Khoản cấp chờ nhận |
| `fragment_quota_grants.xml` | Khoản cấp cho quản trị |
| `fragment_quota_history.xml` | Giao dịch hạn mức |
| `fragment_members.xml` | Thành viên dự án |
| `fragment_admin_cards.xml` | Registry thẻ |
| `fragment_audit.xml` | Sự kiện audit |
| `fragment_approval_group.xml` | Người được giao duyệt |
| `fragment_comparison.xml` | Các quyền Android thêm/bớt |

- `PreviewLists.kt`: các collection minh họa, tách khỏi cấu trúc màn hình và action cố định trong `DesignPreview.kt`.
- `ui/common/PreviewListItem.kt`: dữ liệu hiển thị bất biến, key nhận diện, trạng thái, icon và đích điều hướng.
- `ui/common/PreviewListAdapter.kt`: ViewHolder tái sử dụng và DiffUtil cập nhật theo dữ liệu.
- `ui/common/PreviewStaticAdapter.kt`: header/footer trong cùng viewport, gồm bộ lọc, nút hành động và các card thông tin cố định.
- `item_release_request.xml`, `item_status_card.xml`, `item_icon_row.xml`, `item_permission.xml`: template các dạng hàng. `item_list_row_content.xml` là nội dung icon/tiêu đề dùng chung.
- `item_<màn>_header/footer.xml`: các phần tĩnh được tách từ XML hiện tại, giữ các chỉnh sửa spacing đã có khi chuyển đổi.
- Bộ lọc yêu cầu submit danh sách mới vào adapter; không ẩn/hiện các hàng được khai báo cứng trong Fragment XML.
- Form, menu điều hướng cố định và các bước trạng thái cố định vẫn dùng layout tĩnh.

## Nguyên tắc thiết kế

- Nền sáng trung tính, navy cho vùng nhận diện và teal cho hành động chính; bổ sung amber/violet/red cho trạng thái có nhãn chữ.
- Kích thước vùng chữ theo nội dung; form và trang chi tiết cuộn được. Không đặt chiều cao cố định cho TextView.
- Activity xử lý system bars/cutout/IME. Khi bàn phím mở, ẩn header và bottom navigation để ưu tiên form. Chế độ ngang ẩn hàng thương hiệu để tăng không gian nội dung.
- Palette sáng dùng nhất quán cả khi hệ thống ở dark mode; chưa có một bản thiết kế dark riêng.
- Giá trị hash/ID dùng monospace, không mang ý nghĩa bí mật. PIN không được lưu trong saved state; trường PIN/mật khẩu được xóa khi rời màn hình hoặc app xuống nền.
- Xem so sánh và xác nhận trước khi tới ký chỉ là tương tác UI. Backend vẫn phải kiểm tra comparison/revision/quyền khi tích hợp.
- Trạng thái thẻ đã ký, backend chấp nhận và runner cài thành công là ba mốc khác nhau.

## Luồng xem trước

1. Tổng quan → Xem yêu cầu → yêu cầu đầu → Ký phê duyệt → xác nhận đã xem so sánh → Tiếp tục → xác nhận nội dung → kết nối thẻ.
2. Thẻ → Hồ sơ / Đổi PIN / Biên nhận / Hạn mức. Thẻ → Xác thực thẻ để nhập PIN.
3. Thêm → Kho APK / Triển khai / Quản trị / Kết nối.
Màn `fragment_ui_states` được giữ để kiểm tra các trạng thái, không còn lối vào từ menu Thêm.

## Luồng yêu cầu và bottom sheet

- `RequestFormFragment`: chế độ tạo mới hoặc sửa bản nháp qua argument `request_id`. Lựa chọn và lý do được khôi phục sau recreate và khi quay lại từ back stack.
- `RequestPickerBottomSheet`: dùng chung cho APK, môi trường, thiết bị và người duyệt; danh sách RecyclerView có tìm kiếm, trạng thái không có kết quả, chọn đơn hoặc chọn đủ số người theo chính sách. Chỉ xác nhận mới trả lựa chọn về form bằng Fragment Result; hủy không thay đổi form.
- `bottom_sheet_request_picker.xml`, `item_request_picker.xml`: giao diện chọn dữ liệu. Không thêm destination vào Nav Graph.
- Thiết bị lọc theo môi trường. Đổi môi trường xóa thiết bị và người duyệt cũ để chọn lại theo chính sách. Người tạo yêu cầu không được chọn làm người duyệt.
- `RequestPreviewData`: catalog và quyền thao tác mẫu cho phần thiết kế, không phải xác thực/phân quyền thật. Production cần 2 người, Staging cần 1 người trong dữ liệu mẫu này.
- `RequestDetailFragment`: yêu cầu chờ duyệt hiện ký/từ chối; đã ký một phần hiện hủy phần duyệt của mình; đủ duyệt hiện chuẩn bị triển khai; bản nháp của mình hiện sửa/gửi/rút. Các nút gửi, lưu, rút, hủy vẫn báo chưa khả dụng, chưa gọi API hoặc thay đổi trạng thái nghiệp vụ.
- Các hàng yêu cầu truyền mã mẫu vào màn đích để không mở chung một chi tiết. Bộ kiểm thử cũ về navigation/recycling vẫn áp dụng; `RequestLayoutsTest` bổ sung chọn dữ liệu, lọc theo môi trường, giữ trạng thái khi recreate, hủy lựa chọn, tìm kiếm và action theo yêu cầu.

## Các nhóm layout đã hoàn thiện cho tích hợp

- So sánh: ngữ cảnh yêu cầu, phiên bản đề nghị/bản nền, lần đầu chưa có bản nền và cảnh báo chính sách. Xác nhận gắn với request/revision/comparison_version; không dùng một cờ chung cho toàn app.
- Ký/hủy: dùng chung `fragment_sign` với argument `decision=revoke`. Hủy có lý do và không tính lượt ký. Khi chưa kết nối đầu đọc, trường PIN và nút ký bị vô hiệu; trạng thái `card_connected=true` chỉ dùng để trình bày fixture cho phiên đầu đọc đã kết nối, chưa chứng minh PIN đúng. PIN trong sign/claim/auth/đổi PIN không lưu Bundle và được xóa khi rời màn hoặc recreate. Chưa có ký thật.
- Triển khai: danh sách thể hiện PREPARED/STARTED/SUCCEEDED/FAILED/UNKNOWN/CANCELLED. Chi tiết giữ deployment_id, hiển thị nút chạy/đối soát/rollback phù hợp. Prepare có chọn runner và xác nhận. Rollback chọn bản đã thành công và người duyệt qua sheet.
- Thẻ và hồ sơ: hiển thị riêng bản đồng bộ, trạng thái chưa kết nối, hiệu lực khóa/PIN và số lần thử chưa đọc. Chi tiết thẻ quản trị tách khỏi Hồ sơ cá nhân. Chọn ảnh/APK từ bộ chọn tệp Android chỉ đọc metadata; chưa upload hoặc ghi lên thẻ.
- Hạn mức: dữ liệu đồng bộ và giao dịch chờ đối soát; danh sách khoản cấp riêng cho Admin; màn chi tiết khoản cấp ở chế độ Admin không hiện nhận hộ/PIN. Hủy khoản cấp cần xác nhận, chưa thực thi.
- Quản trị: các sheet XML cho lý do/xác nhận, cấu hình kết nối, chính sách APK + số người duyệt, thời hạn thẻ, thành viên + bốn vai trò dự án (thêm/sửa/gỡ vai trò; vô hiệu hóa tài khoản không phải chính mình trong fixture), và thiết lập tài khoản/dự án/môi trường/thiết bị/runner. Quyền Admin không phải một membership dự án.
- Trạng thái chung: `view_workflow_status`, `view_project_freeze`, `view_content_state`. Danh sách hỗ trợ argument `ui_state=loading|empty|error|forbidden`; dự án khóa dùng `frozen=true`. Đây là dữ liệu trình bày, chưa có phân quyền hoặc kiểm tra từ API.
- Nhập mã web: Thêm → Mở công việc từ web. Chỉ chuyển ID, không nhận token/challenge của phiên web. Bộ dữ liệu cục bộ nhận RP-2026-042/043/041 (yêu cầu), AP-2026-043 (hủy duyệt), các DP trong WorkflowSamples (triển khai), QG-2026-020 (nhận lượt). Mã khác báo chưa thể tải vì chưa nối máy chủ. API integration phải thay resolver cục bộ bằng truy vấn có quyền.
- `WorkflowLayoutController` chỉ bind trạng thái mẫu và tương tác của layout; `WorkflowActionSheet` điều phối biểu mẫu XML. Mọi mutation vẫn báo chưa khả dụng/chưa gửi; không tạo phê duyệt, cộng/trừ lượt, đổi PIN hoặc báo cài đặt thành công giả.
- Các lựa chọn cấu hình URL chỉ được giữ trong state màn hình và không chứng minh dịch vụ đã kết nối. Ảnh/tệp chọn chỉ giữ tên và dung lượng; chưa có luồng upload hay lưu URI cho công việc nền.

## Kiểm tra và ảnh giao diện

`WorkflowLayoutsTest` kiểm tra tách xác nhận giữa các yêu cầu/phiên bản so sánh, PIN khi hủy duyệt, nhận mã công việc, 6 trạng thái triển khai, chọn runner, quản trị thẻ/khoản cấp, freeze/content states và cấu hình URL cục bộ. Chạy instrumentation với `-e capture_layouts true` để chụp các màn qua `LayoutCapture`; ảnh được lấy về `docs/previews/workflow/`.

## Nội dung giao diện

Đã bỏ banner bản thiết kế, mô tả kỹ thuật/backend/bridge, thẻ hướng dẫn và menu xem thử trạng thái. Tiêu đề phụ chỉ giữ mã yêu cầu hoặc mã triển khai khi cần ngữ cảnh. Nhãn nút và thông báo dùng ngôn ngữ ngắn gọn dành cho người dùng; vẫn giữ giới hạn nhập liệu, xác nhận phê duyệt và cảnh báo tác động. Các hành động chưa được tích hợp báo chưa khả dụng, không báo thành công.

Live dùng `view_live_quota_list` (RecyclerView và header cuộn), `view_live_quota_form`, `view_live_quota_detail`, `view_live_quota_status` để bind `QuotaViewModel`. Không thêm Activity/Fragment hoặc destination mới cho giai đoạn 4; các route quota trong Nav Graph được dùng lại. Chủ thẻ chỉ đọc chi tiết trong lúc chưa có API nhận lên thẻ qua Bridge; Admin tạo/hủy qua backend thật khi cấu hình server. Ảnh kiểm thử HTTP fixture ở `docs/previews/quota/`.

Giai đoạn 5 Live dùng `view_live_deployment_list` (RecyclerView/header cuộn), `view_live_deployment_detail`, `view_live_prepare`, `view_live_rollback`, `view_live_deployment_status` và `dialog_deployment_runner`. Route/Fragment trong Nav Graph giữ nguyên. Form rollback mở chi tiết DRAFT để gửi duyệt riêng; chi tiết triển khai chỉ báo kết quả từ backend. Ảnh ở `docs/previews/deployments/`.

Giai đoạn 6 Live dùng `view_live_account_list`, `view_live_account_status`, `view_live_personal_profile`, `view_live_personal_photo`, `view_live_change_pin`, `item_account_field` và `dialog_account_editor`. Màn quản trị và dữ liệu cá nhân có ViewModel/Repository riêng; trường mật khẩu/PIN không lưu state. Thêm `RecoveryFragment` trong `nav_more`, dùng lại layout danh sách chung. Profile/ảnh/biên nhận đặt tên rõ dữ liệu trên hệ thống; không giả đã ghi hoặc giải phóng bộ nhớ thẻ. Giai đoạn này không chụp ảnh hoặc chạy test UI theo yêu cầu người dùng.

## Phạm vi còn lại khi tích hợp

Các mục dưới đây mô tả bộ thiết kế Preview. Phần tài khoản/dự án, APK, yêu cầu phát hành, so sánh/kiểm chứng và hạn mức/cấp-hủy khoản cấp đã được tích hợp riêng trong Live; xem `ANDROID_IMPLEMENTATION.md`.

Các form chọn ảnh/APK, cấp thẻ, quản trị, runner và mutation hiện là bố cục cùng thông báo minh họa. Bộ chọn APK có sẵn trong kho và các lựa chọn của form đã hoạt động với dữ liệu mẫu. Đã có bộ chọn tệp APK/ảnh từ thiết bị ở mức chọn và hiển thị metadata. Chưa có upload, dữ liệu phân trang, thông báo/deep link hoặc thực thi nghiệp vụ.

Ảnh/chức vụ trên thẻ, hạn mức, comparison/verification mở rộng, duyệt hai người và freeze phụ thuộc hợp đồng backend/bridge/applet mới trong spec. Không suy luận tính năng được hỗ trợ từ bộ giao diện này.

## Kiểm chứng

- Build app và APK instrumentation bằng Gradle/JBR của Android Studio.
- `NavigationGraphTest` của các giai đoạn trước: đã kiểm tra 41 destination cũ; chưa chạy lại cho destination khôi phục Live theo yêu cầu không test UI ở giai đoạn 6. Các ca trước đi qua 41 destination bằng điều hướng thực, kiểm tra action và lối tắt chéo tab, kiểm tra năm tab, xác nhận so sánh trước ký, khôi phục sau recreate, không giữ PIN, lịch sử riêng từng tab/reselect, lối tắt vào thẳng trang chi tiết và xóa lịch sử khi vào workspace từ đăng nhập. Kiểm thử RecyclerView bổ sung bộ lọc theo dữ liệu, danh sách 200 hàng, cuộn tới cuối và xóa trạng thái cũ khi bind lại hàng.
- Ảnh chụp giao diện thực tế ở `docs/previews/`; kết quả instrumentation ở `instrumentation.txt`.
- Android lint kiểm tra tài nguyên và tương thích API. Một số cảnh báo typography áp dụng nhầm cho ID có dấu gạch nối; chúng được giữ đúng dữ liệu.

Các kiểm tra này xác nhận bộ giao diện, không xác nhận E2E Java Card/backend hoặc bảo mật nghiệp vụ.

## Công cụ backend trong Live — giai đoạn 7

`BackendToolsFragment` là destination thứ 43 trong `nav_more`, dùng `view_live_backend_tools.xml`. Lối vào ở Chọn dự án và Tổng quan/Thêm; lối tắt từ quản trị, thẻ, khoản cấp, APK, lịch sử và duyệt. Danh mục và đối tượng là RecyclerView; header cuộn, input dùng kích thước thích ứng, text từ string resources.

Danh mục theo quyền gồm runner, CSV/APK, ledger dự án, cảnh báo/lịch sử khóa/PIN, ảnh/archives, enrollment, nhận quota, nộp quyết định và bằng chứng sự kiện, đối soát, xử lý sự cố và lab verification. Dữ liệu đúng chủ thẻ được kiểm tra trước nộp. Tệp JSON là bằng chứng công khai để bàn giao khi thiếu Bridge, không có PIN/private key. Token runner không hiển thị nguyên văn, chỉ xuất một lần trong hai phút qua SAF. Xem [phạm vi API](BACKEND_API_COVERAGE.md).

Giai đoạn 7 chỉ build/lint/unit test, không chạy test UI hoặc emulator; các ảnh Preview cũ không xác nhận bố cục mới.
