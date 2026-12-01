# ReleasePass — giao diện Android XML dùng chung

Ứng dụng dùng Kotlin, Android Views/XML, Material Components, một `MainActivity` và Nav Graph có 43 destination Fragment. Live và Preview dùng **cùng layout, Fragment, Controller, ViewModel và repository**. Sửa giao diện tại `app/src/main/res/layout` áp dụng cho cả hai flavor.

## Chạy ứng dụng

- `liveDebug`: dữ liệu HTTP thật, người dùng đăng nhập và chọn dự án.
- `previewDebug`: tự mở tài khoản/dự án minh họa bằng dữ liệu offline. Vẫn sử dụng đầy đủ luồng MVVM của cùng giao diện; các thao tác thay đổi nghiệp vụ, tải tệp và kết nối Bridge/runner trả trạng thái chỉ xem trước. Không dùng credential hoặc PIN thật.
- `liveRelease`: HTTPS, cần cấu hình backend triển khai. `previewRelease` bị tắt.

Hai flavor có application ID riêng, có thể cài song song. Không còn `BuildConfig.PREVIEW_MODE`, nhánh inflate riêng cho Preview hoặc layout trong `src/live/res`/`src/preview/res`.

## Cấu trúc

```text
src/main/
  java/.../AppScreens.kt             Registry route → layout + tiêu đề
  java/.../MainActivity.kt           Host NavController và workspace
  java/.../ReleasePassFragment.kt    Bind các controller dùng chung
  java/.../ui/                      Fragment, Controller, ViewModel, Adapter
  java/.../core/AppContainer.kt      Nối repository với transport theo flavor
  res/layout/                       Một bộ XML chung
  res/navigation/nav_graph.xml      43 destination; tools:layout khớp registry
src/live/java/.../data/
  VariantDataSource.kt              HTTP thật; không tự đăng nhập
src/preview/
  java/.../data/VariantDataSource.kt Phiên mẫu và dữ liệu offline
  java/.../data/PreviewTransport.kt  Đọc fixture; không fallback sang mạng
  java/.../data/PreviewAccess.kt     Giới hạn đọc và phiên mẫu
  assets/preview_catalog.json       Dữ liệu minh họa, chỉ đóng gói Preview
```

Luồng chung: **Fragment/Controller → ViewModel + StateFlow → Repository → API client → transport theo flavor**. Preview đi qua cùng parser DTO, kiểm tra phạm vi tài khoản/dự án và renderer như Live. Các tên class `Live…Controller` là tên từ lần tích hợp backend trước; hiện chúng bind cả hai flavor.

## Layout Activity, Fragment và phần dùng chung

Có **35 file XML layout**: 1 Activity, 21 layout màn hình, 4 item, 1 bottom sheet, 3 dialog và 5 view dùng chung. Có 43 destination Fragment vì các màn cùng cấu trúc tái sử dụng một XML; mỗi route chỉ có một lựa chọn layout trong `AppScreens`.

`activity_main.xml` thuộc `MainActivity`, chứa header/chọn dự án, `FragmentContainerView` và bottom navigation. Các `fragment_*.xml` dưới đây thuộc màn hình; các `item_*.xml`, `view_*.xml`, dialog và bottom sheet là thành phần tái sử dụng.

| Layout chung | Route sử dụng |
| --- | --- |
| `fragment_backend_tools.xml` | `backend_tools`, `enrollment` |
| `fragment_account_list.xml` | `recovery`, `card_detail`, `receipts`, `receipt_detail`, `archives`, `admin`, `members`, `admin_cards`, `policy`, `release_control`, `audit`, `connection` |
| `fragment_quota_list.xml` | `quota_grants`, `quota`, `quota_history` |
| `fragment_workspace.xml` | `home`, `more` |
| `fragment_login.xml` | `login` |
| `fragment_projects.xml` | `projects` |
| `fragment_release_list.xml` | `requests`, `artifacts` |
| `fragment_request_detail.xml` | `request_detail` |
| `fragment_request_form.xml` | `request_form` |
| `fragment_approval.xml` | `comparison`, `sign`, `approval_group`, `verification`, `card`, `card_auth` |
| `fragment_profile.xml` | `profile` |
| `fragment_photo.xml` | `photo` |
| `fragment_change_pin.xml` | `change_pin` |
| `fragment_quota_claim.xml` | `quota_claim` |
| `fragment_upload.xml` | `upload` |
| `fragment_deployment_list.xml` | `deployments`, `history` |
| `fragment_prepare.xml` | `prepare` |
| `fragment_deployment_detail.xml` | `deployment_detail` |
| `fragment_rollback.xml` | `rollback` |
| `fragment_admin_grant.xml` | `admin_grant` |
| `fragment_unavailable.xml` | `ui_states` |

`fragment_unavailable` dành cho route `ui_states` chưa được mở như tính năng sản phẩm. Các màn đã tích hợp có loading/error/empty ngay trong layout chung của nhóm tính năng, không dùng một bộ màn trạng thái Preview riêng.

## Navigation và vòng đời

- `nav_home`, `nav_requests`, `nav_card`, `nav_history`, `nav_more` là năm graph tab. Login nằm ngoài các tab. Back stack do Navigation Component quản lý.
- Quyền tài khoản/dự án áp dụng thống nhất cho cả hai flavor. Tài khoản mẫu Preview có các vai trò để mở những màn minh họa; đó là dữ liệu mẫu riêng của Preview.
- Màn theo tài khoản như hồ sơ, hạn mức và quản trị có thể mở trước khi chọn dự án theo quyền. Màn theo dự án kiểm tra project scope.
- Dialog gắn với vòng đời view; các trường PIN/pairing được dọn khi dừng màn. Chọn tệp và thao tác bất đồng bộ giữ ràng buộc tài khoản/đối tượng.
- Không giữ navigation hoặc kết quả ký/cài giả trong Controller Preview riêng.

## Quy ước giao diện

- TextView dùng kích thước thích ứng với nội dung; màn dài cuộn, danh sách dùng RecyclerView.
- Nội dung UI thực nằm trong string resources, dữ liệu API bind lúc render. `tools:` chỉ phục vụ Layout Editor.
- Form yêu cầu và upload dùng lại phần nội dung đã có; loading/error/retry được đưa vào `view_release_status` trong vùng cuộn.
- Icons Lucide là VectorDrawable dùng chung; giấy phép tại `THIRD_PARTY_NOTICES.md`.

## Chuyển đổi và kiểm chứng

Đã bỏ layout/binding prototype riêng (`DesignPreview`, `PreviewLists`, `WorkflowLayoutController` và các helper mẫu liên quan), chuyển các layout `view_live_*` thành tên màn/phần dùng chung. Những test UI Preview chỉ phục vụ cấu trúc prototype cũ được gỡ cùng prototype; không thêm hoặc chạy UI test mới trong đợt này.

Các tệp cũ đã có trong Git HEAD trước chuyển đổi. Thay đổi có sẵn của người dùng trong `BackendToolsApi.kt` được giữ nguyên. Build hai flavor đã qua, 82 unit test Live và 85 unit test Preview đều thành công; lint 0 lỗi, 57 cảnh báo mỗi flavor. Kết quả chi tiết ghi ở `docs/validation/shared-layout-checks.txt`; ảnh/log UI ở `docs/previews/` thuộc thiết kế cũ, không xác nhận bộ layout hiện tại.

Đối chiếu nghiệp vụ và giới hạn Bridge tại [ANDROID_IMPLEMENTATION.md](ANDROID_IMPLEMENTATION.md), [BACKEND_API_COVERAGE.md](BACKEND_API_COVERAGE.md) và [BRIDGE_INTEGRATION.md](BRIDGE_INTEGRATION.md).
