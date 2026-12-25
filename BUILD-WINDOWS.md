# Build va bao tri Coc Pro tren Windows 10/11

- Cai Git for Windows, GitHub CLI, Android Studio, JDK 17 va Gradle 8.9 tu nguon chinh thuc. Dung SDK Manager cai Android SDK Platform 35 va Build-Tools 35.0.0.
- Dat JAVA_HOME, ANDROID_HOME (thu muc SDK), them java va gradle vao PATH. Mo PowerShell moi, kiem tra `java -version` va `gradle --version`.
- Dang nhap GitHub CLI bang `gh auth login` va chon GitHub.com; dung `gh auth setup-git` de clone repository rieng tu. Khong chia se token, keystore hay mat khau.
- Chon dung branch/tag/commit can build. Khong coi main la phien ban moi nhat; doi chieu GitHub Releases.
- Chi build APK thu nghiem tren may ca nhan neu chua xac minh khoa ky goc. Debug APK mac dinh KHONG thay the APK da ky bang khoa phat hanh. Khong go cai dat ban dang dung de ep cai ban test.
- Muon phat hanh: su dung dung quy trinh ky trong workflow hien co, khoa ky goc da sao luu rieng, kiem tra apksigner va package/versionCode; khong tao khoa moi tuy tien. Khong commit khoa hoac token.
- GitHub Actions: chon workflow tu tab Actions, Run workflow va dung nhanh. Build cloud theo yeu cau; kiem thu bao mat, bot va deploy web giu nguyen. Artifact moi het han sau 3 ngay (neu cu ngan hon thi giu nguyen). Tai APK can giu truoc khi het han.
- Khong dung runner tu lau tru cho repository public hoac workload khong tin cay. Neu can tu dong hoa self-hosted, cai runner rieng cho private repo tren may/VM rieng; workflow Ubuntu hien tai co bash/KVM/SDK nen khong chuyen truc tiep sang Windows runner.
- Khong xoa artifact cu cho den khi da sao luu va xac minh SHA-256, kiem tra GitHub Releases va trang Billing.

## Build Android test
Chay `powershell -NoProfile -File .\tools\build-local-test.ps1`. Chi dung voi source hien co tren nhanh da checkout; de phat hanh can quy trinh ky goc.
