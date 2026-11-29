# Google Play 출시 가이드

이 저장소의 앱을 Google Play에 처음 올릴 때 필요한 작업을 순서대로 정리했습니다.
정책 내용은 2026년 11월 기준입니다. 제출 전에 Play Console에 표시되는 최신 안내를 한 번 더 확인하세요.

## 1. 이 버전이 Play 정책을 지키는 방식

| 정책 | 앱에서 처리한 방법 |
|---|---|
| **지식재산권 / 기기 및 네트워크 악용** — YouTube 서비스 약관을 위반하여 동영상을 다운로드하는 앱 금지 | YouTube 관련 도메인(`youtube.com`, `youtu.be`, `googlevideo.com` 등)을 차단합니다. 입력한 주소뿐 아니라 **리디렉션 단계마다**, 그리고 **웹페이지에서 찾은 링크마다** 검사합니다 (`data/UrlPolicy.kt`). |
| 저작권 침해 조장 금지 | 첫 실행 시 동의 안내, 홈 화면 안내 카드, 스토어 설명에 "권리가 있는 콘텐츠만" 문구를 넣었습니다. 스토어 설명과 아이콘에 다른 서비스의 이름·로고를 쓰지 않았습니다. |
| DRM·스트리밍 우회 금지 | HLS(`.m3u8`)·DASH(`.mpd`)는 지원하지 않고 안내 메시지만 표시합니다. 스크립트를 실행하거나 암호화를 푸는 기능이 없습니다. |
| 대상 API 수준 | 2026년 8월 31일부터 신규 앱과 업데이트는 **Android 16 (API 36)** 이상을 타겟해야 합니다. `targetSdk = 36`. |
| 민감한 권한 | `INTERNET`과 Android 9 이하 전용 `WRITE_EXTERNAL_STORAGE`(maxSdkVersion 28)만 사용합니다. `MANAGE_EXTERNAL_STORAGE`, `QUERY_ALL_PACKAGES`, 포그라운드 서비스, 알림 권한이 필요 없습니다 (다운로드는 시스템 DownloadManager가 처리). |
| 사용자 데이터 | 광고·분석 SDK가 없고 개발자에게 데이터를 보내지 않습니다. 개인정보처리방침: `docs/privacy-policy.md`. |
| 16KB 페이지 크기 | 네이티브 라이브러리(.so)가 없어 해당 없음. |

## 2. 출시 전 준비

### 2-1. 업로드 키 만들기 (한 번만)

```bash
keytool -genkeypair -v -keystore upload-keystore.jks -keyalg RSA -keysize 2048 -validity 10000 -alias upload
```

```bash
cp keystore.properties.example keystore.properties
```

`keystore.properties`에 비밀번호를 채웁니다. `upload-keystore.jks`와 `keystore.properties`는 `.gitignore`에 들어 있어 커밋되지 않습니다.
**키 파일과 비밀번호는 반드시 따로 백업하세요.** Play 앱 서명을 쓰면 업로드 키를 잃어버려도 재설정을 요청할 수 있지만 며칠이 걸립니다.

### 2-2. 릴리스 번들(AAB) 빌드

```bash
./gradlew bundleRelease
```

결과물:
- `app/build/outputs/bundle/release/app-release.aab` — Play Console에 업로드
- `app/build/outputs/mapping/release/mapping.txt` — 같은 버전에 "ReTrace 매핑 파일"로 업로드하면 충돌 로그를 읽을 수 있습니다

업데이트를 올릴 때마다 `app/build.gradle.kts`의 `versionCode`를 1씩 올리고 `versionName`을 바꿉니다.

GitHub Actions로 빌드하려면 저장소 Secrets에 다음 값을 넣고 **Actions → Android → Run workflow**를 실행하세요.

| Secret | 값 |
|---|---|
| `UPLOAD_KEYSTORE_BASE64` | `base64 -w0 upload-keystore.jks` 출력 |
| `UPLOAD_KEYSTORE_PASSWORD` | 키 저장소 비밀번호 |
| `UPLOAD_KEY_ALIAS` | `upload` |
| `UPLOAD_KEY_PASSWORD` | 키 비밀번호 |

### 2-3. 개인정보처리방침 공개 URL

Play는 공개적으로 접근 가능한 개인정보처리방침 URL을 요구합니다.

1. 이 브랜치를 `main`에 병합합니다.
2. GitHub 저장소 → **Settings → Pages** → Source: *Deploy from a branch*, Branch: `main`, 폴더: `/docs`.
3. 몇 분 뒤 `https://leegoenhwi.github.io/VideoDownloader-Android/privacy-policy` 가 열리는지 확인합니다.

앱의 "앱 정보 → 개인정보처리방침" 버튼도 이 주소를 엽니다 (`ui/FileActions.kt`의 `AppLinks.PRIVACY_POLICY`). 저장소 이름이나 주소를 바꾸면 이 상수도 함께 바꾸세요.
저장소가 비공개라면 GitHub Pages 대신 Google Sites나 Notion 공개 페이지 등에 같은 내용을 올리고 주소를 바꾸면 됩니다.

## 3. Play Console 설정

### 3-1. 앱 만들기
- 앱 이름: 비디오 다운로더 / 기본 언어: 한국어
- 앱 또는 게임: 앱 / 무료
- 패키지 이름: `io.github.leegoenhwi.videodownloader` (첫 업로드 후에는 바꿀 수 없습니다)

### 3-2. 앱 콘텐츠 (정책 → 앱 콘텐츠)

| 항목 | 답변 |
|---|---|
| 개인정보처리방침 | 2-3의 URL |
| 광고 | 광고 없음 |
| 앱 액세스 권한 | 모든 기능을 제한 없이 사용 가능 (로그인 없음) |
| 콘텐츠 등급 | 설문 작성 — 카테고리 "기타(유틸리티 등)". 폭력·성적 콘텐츠·도박 등 모두 "아니요". 사용자 간 상호작용·위치 공유·디지털 상품 구매 "아니요". 웹의 임의 콘텐츠를 내려받을 수 있으므로 설문에 해당 질문이 나오면 사실대로 답하세요. |
| 타겟층 | **만 18세 이상** 권장 (어린이 포함 연령대를 고르면 가족 정책 심사가 추가됩니다) |
| 데이터 보안 | 아래 3-3 참고 |
| 정부 앱 / 금융 기능 / 건강 / 뉴스 | 모두 해당 없음 |

### 3-3. 데이터 보안 양식

- 사용자 데이터를 수집하거나 공유하나요? → **아니요**
  - 근거: 개발자 서버가 없고, 광고·분석·충돌 보고 SDK가 없습니다. 사용자가 입력한 링크는 사용자가 직접 요청한 웹사이트로만 전송되며(사용자 주도 전송), 개발자는 어떤 데이터도 받지 않습니다.
- 전송 중 데이터 암호화 → HTTPS만 사용합니다 (`http://` 주소는 `https://`로 바꿔 요청하며, 앱은 평문 HTTP를 허용하지 않습니다).
- 데이터 삭제 요청 → 계정이 없으므로 해당 없음.

나중에 Firebase Crashlytics, AdMob 같은 SDK를 추가하면 이 답변과 개인정보처리방침을 반드시 고쳐야 합니다.

### 3-4. 스토어 등록정보

`docs/play-store/listing-ko.md`, `listing-en.md`의 문구와 이미지를 사용하세요.
- 앱 아이콘: `docs/play-store/icon-512.png`
- 그래픽 이미지: `docs/play-store/feature-graphic-ko.png` (영어 등록정보에는 `feature-graphic-en.png`)
- 휴대전화 스크린샷 2장 이상은 실제 기기나 에뮬레이터에서 촬영해야 합니다. 화면에 다른 회사 로고나 저작권 있는 영상이 보이지 않게 하세요.

**피해야 할 것**: 제목·설명·스크린샷에 YouTube, Instagram, TikTok 등 다른 서비스 이름이나 로고를 넣지 마세요. "○○ 다운로더"처럼 보이면 지식재산권·사칭 정책 위반으로 거부됩니다.

## 4. 테스트와 출시

### 개인 개발자 계정의 비공개 테스트 요건
2023년 11월 13일 이후 만든 **개인** 개발자 계정은 프로덕션 출시 전에
**테스터 12명 이상이 14일 연속 참여한 비공개 테스트**를 마쳐야 프로덕션 액세스를 신청할 수 있습니다. (조직 계정은 해당 없음)

1. 테스트 및 출시 → 테스트 → **비공개 테스트** 트랙 만들기
2. 테스터 이메일 목록(12명 이상) 추가 → AAB 업로드 → 검토 후 출시
3. 테스터가 옵트인 링크로 참여하고 14일 동안 설치 상태 유지
4. 대시보드 → **프로덕션 액세스 신청**
5. 승인되면 프로덕션 트랙에 같은 AAB(또는 새 버전) 출시

### 출시 전 확인 목록
- [ ] `versionCode` 증가
- [ ] `./gradlew testDebugUnitTest lintRelease bundleRelease` 성공
- [ ] 실제 기기에서: 직접 동영상 링크 다운로드, 웹페이지 링크 탐색, 공유 메뉴로 링크 받기, 내 파일에서 열기/공유/삭제
- [ ] YouTube 링크(`youtu.be/...`)를 넣으면 "지원하지 않음"이 나오는지
- [ ] Android 9 이하 기기(또는 에뮬레이터)에서 저장소 권한 요청 후 저장되는지
- [ ] 개인정보처리방침 URL이 열리는지
- [ ] Play Console의 "출시 전 보고서"(Pre-launch report)에 비정상 종료가 없는지

## 5. 심사에서 거부되었을 때

- **지식재산권 / 기기 및 네트워크 악용**: 거부 메일에 언급된 사이트가 있으면 `UrlPolicy.blockedDomains`에 추가하고, 스토어 설명에 해당 서비스 이름이 있는지 확인하세요. 저작권자의 서면 허가가 있다면 이의 신청 시 첨부할 수 있습니다.
- **메타데이터**: 설명에서 과장 표현("모든 사이트", "무제한" 등)과 다른 브랜드 이름을 빼세요.
- **개인정보처리방침**: URL이 로그인 없이 열리는지, PDF가 아닌 웹페이지인지 확인하세요.
