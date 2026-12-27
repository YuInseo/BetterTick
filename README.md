<div align="center">

# Daydrift

### 일정부터 일기까지, 내 하루에 맞게.

**일정 · 할 일 · 습관 · 일기 · 가계부를 한곳에서 관리하는 Android 앱입니다.**

[![Android](https://img.shields.io/badge/Android_9+-3DDC84?style=flat-square&logo=android&logoColor=white)](https://github.com/YuInseo/BetterTick/releases/tag/latest-debug)
[![Kotlin](https://img.shields.io/badge/Kotlin-7F52FF?style=flat-square&logo=kotlin&logoColor=white)](https://kotlinlang.org/)
[![Jetpack Compose](https://img.shields.io/badge/Jetpack_Compose-4285F4?style=flat-square&logo=jetpackcompose&logoColor=white)](https://developer.android.com/compose)
[![CI](https://github.com/YuInseo/BetterTick/actions/workflows/ci.yml/badge.svg)](https://github.com/YuInseo/BetterTick/actions/workflows/ci.yml)

**[APK 다운로드](https://github.com/YuInseo/BetterTick/releases/download/latest-debug/Daydrift.apk)** · **[릴리즈](https://github.com/YuInseo/BetterTick/releases/tag/latest-debug)** · **[버그 제보 · 기능 제안](https://github.com/YuInseo/BetterTick/issues)**

</div>

---

## 주요 기능

### 🗓️ 달력

- **월 · 주 · 일 · 목록 · 연도 보기**로 일정을 살펴보고, 드래그로 날짜를 옮기거나 타임라인에 새 일정을 만듭니다.
- 날짜 제목을 좌우로 밀면 하루씩 이동합니다. 사진이 한 줄에 다 보이면 사진 위에서도 날짜를 바꿀 수 있습니다. 사진이 화면을 넘으면 좌우로 밀어 다른 사진을 봅니다.
- 한국 공휴일과 대체공휴일을 표시합니다.

### 근무표

- **근무자용 → 기간 등록**에서 시작일과 종료일을 직접 고르고 근무 순서를 확인한 뒤 등록합니다. 빈 날짜에서 **이날부터 기간 등록**을 눌러 시작일을 미리 채울 수도 있습니다. 종료일을 포함하며 하루만 지정해도 됩니다. 이미 직접 등록한 근무는 그대로 두고, 기존 반복 근무나 다른 근무지와 겹치면 등록을 중단합니다.
- **근무자용**의 오늘 카드에서 **다음 근무**와 **다음 비번·휴무**를 누르면 해당 날짜의 근무와 휴가를 바로 편집할 수 있습니다. 현재 근무지에서 앞으로 90일 안에 예정된 날짜만 표시합니다.
- 기본 근무표를 좌우로 밀면 이전·다음 주나 달로 이동합니다. 큰 글씨나 좁은 화면에서 한 주가 다 보이지 않으면 좌우로 밀어 가려진 날짜를 보고 화살표로 주나 달을 바꿉니다. **주간**과 **월간**을 바꿔도 마지막으로 누른 날짜가 보이며, 기간 등록 후에는 시작일로 이동합니다.
- 새 근무는 종일 일정으로 등록되고 기존 근무는 시간이 유지됩니다. 저장 전에 변경 내용과 해당 근무의 휴가 일수를 확인하세요. 휴가만 지우려면 **휴가 없음**을 선택합니다. 저장과 삭제에는 인터넷 연결이 필요합니다.
- **남은 휴가**를 누르면 근무지별 사용 내역이 열립니다. 반복 일정에서 **근무 삭제**를 선택하면 해당 날짜의 근무와 휴가만 빠집니다. 메모나 완료 기록이 있는 날짜는 상세 보기에서 먼저 확인하세요.
- 주간·야간·비번·휴무는 기본으로 **근무자용**에서만 보여요. **달력 → ⋯ → 주야비휴 표시** 또는 근무자용 상단 조절 버튼에서 달력, 할 일, 주간 달력 위젯, 리마인더 위젯을 각각 켤 수 있습니다. 선택은 이 기기에 저장됩니다.
- 달력에서 표시를 켜면 주야비휴가 일반 일정보다 위에 보입니다. 시간표에서는 원래 시간대에 표시됩니다. 표시를 꺼도 근무와 휴가 기록, 알림은 유지되며 일근·당직과 일반 할 일은 계속 보입니다.

- **설정 → 근무지**에서 오늘과 내일의 근무를 확인하고 **근무표 바로 보기**로 월별 근무표를 엽니다. 다른 회사는 회사 이름을 누른 뒤 **근무 스케줄**을 선택하세요.
- 근무표 상단의 **다음 근무**와 **다음 비번·휴무**를 누르면 해당 날짜로 이동합니다. 내일부터 90일 동안 이 근무지에 등록된 일정에서 가장 가까운 날짜를 찾습니다. 일정이 없는 날은 휴무로 세지 않습니다.
- 날짜나 근무 종류를 누르면 해당 일정만 모아 볼 수 있습니다. **근무표 복사**와 **선택 일정 복사**에는 날짜, 근무 종류, 지정한 시간만 들어갑니다. 회사 이름과 메모는 포함되지 않습니다.
- **주·야·비·휴 반복 등록**에서 시작일을 고르고 주야비휴, 주주야야비비, 당비휴 중 하나를 선택하세요. 하루씩 순서를 바꾸거나 비워 둘 수 있습니다. 종료일과 첫 2주 미리보기를 확인하고 **반복 적용**을 누르면 근무표에 종일 일정으로 추가됩니다.
- 직접 등록한 근무는 유지하고 그 날짜만 건너뜁니다. 근무 순서는 그대로 이어지며 퇴사일과 다음 회사의 근무 시작일을 반영합니다. 다른 반복 근무와 충돌할 수 있으면 저장 전에 알려 드립니다.

### 휴가

- 달력 왼쪽 아래 버튼이나 **설정 → 근무지 → 휴가 잔여·사용 내역**에서 병가·연가·지휴·특휴를 확인하세요. 이전 근무지는 회사 이름을 눌러 엽니다.
- 위쪽 카드에서 월을 바꾸면 해당 시점의 기준 기간과 잔여 일수가 표시됩니다. **전체 사용 내역**에서 항목을 펼치면 날짜별 차감 일수와 예정일을 볼 수 있습니다. **휴가 내역 복사**는 회사 이름과 메모를 제외한 잔여 일수와 전체 사용 내역을 복사합니다.
- 달력에서 근무 일정을 열어 **휴가**를 누르면 그날의 휴가를 지정하거나 해제할 수 있습니다. 전병가·후병가는 병가에서, 전반차·후반차는 연가에서 각각 4시간(0.5일)을 차감합니다. 밤을 넘기는 근무의 종일 휴가는 근무가 걸친 날짜 수로 계산합니다.

### ✅ 반복 일정과 할 일

- 목록, 태그, 우선순위, 고정, 알림으로 할 일을 정리합니다.
- 매일·매주·매달·매년 반복과 직접 설정한 주기를 지원합니다.
- 할 일을 다른 할 일 아래로 끌어 놓아 하위 할 일로 연결합니다.
- 반복 할 일은 날짜별로 완료할 수 있고, 한 번의 체크로 전체 반복을 완료하도록 설정할 수도 있습니다.
- 빠른 추가에서 **메모 추가**를 누르면 키보드 위에 서식 도구가 나타납니다. **+**로 블록을 넣고 **Aa**로 종류를 바꾸거나, 문장을 선택해 굵게·밑줄·링크 등을 적용할 수 있습니다.
- 메모는 해당 날짜에만 남기거나 모든 반복에 표시할 수 있습니다.
- 내일로 미루기, 삭제 실행 취소, CSV 가져오기·내보내기를 지원합니다.

### 💰 월급과 가계부

- 월급일과 지급·공제 항목을 설정하고, 월별·분기별·연간 수입을 확인합니다.
- 매월 반복, 분기별, 매년 지정한 달, 일회성 항목을 등록하고 실제 수령액을 월별로 수정할 수 있습니다.
- 추가 수입과 지출을 기록해 **이번 달 수입과 지출, 남은 금액**을 함께 살펴봅니다.
- 필요할 때 군 복무 급여 계산을 켤 수 있습니다. 입대일과 복무 유형을 기준으로 계산하며, 계급별 기간과 금액도 직접 조정할 수 있습니다.

### 🎯 하루를 채우는 도구

| 도구 | 할 수 있는 일 |
| --- | --- |
| 습관 | 매일의 실천을 체크하고 기록과 통계 확인 |
| 뽀모도로 | 집중 타이머·스톱워치와 집중 기록 |
| 일기 | 날짜별로 하루의 기록 남기기 |
| 아이젠하워 매트릭스 | 중요도와 긴급도에 따라 할 일 정리 |

### 📱 앱 밖에서도 빠르게

- 홈 화면 위젯에서 **주·야·비·휴**를 켜면 날짜별로 색과 글자를 함께 표시합니다. 같은 종류의 위젯에는 같은 표시 설정이 적용됩니다.
- 주간 달력 위젯의 화살표로 다른 주를 보고 **오늘**을 누르면 이번 주로 돌아옵니다. 위젯을 여러 개 두면 각각 다른 주를 볼 수 있습니다. 두 달에 걸친 주는 두 달을 함께 표시합니다.
- 할 일·습관 알림과 하루 요약을 받고, 알림에서 바로 완료하거나 10분 뒤로 미룰 수 있습니다.
- 잠금화면 입력과 다른 앱 위에 표시되는 빠른 추가를 지원합니다.
- 테마와 강조색, 시간 표시, 주 시작 요일, 하단 탭의 순서와 구성을 내 방식에 맞게 바꿀 수 있습니다.
- **설정 → 외관 → 스타일 스킨**에서 복숭아 노트, 라벤더 꿈, 초록 정원을 선택하면 캐릭터 탭과 꽃잎 날짜 도장이 함께 바뀝니다. 기본 스타일로 돌아가면 저장해 둔 강조색을 다시 씁니다.

## 시작하기

1. **[최신 APK](https://github.com/YuInseo/BetterTick/releases/download/latest-debug/Daydrift.apk)**를 내려받아 설치합니다.
2. 할 일과 일정에 반복 주기·알림을 추가합니다.
3. 자주 쓰는 기능으로 하단 탭을 구성하고 위젯을 배치합니다.

> **설치 안내**  
> 현재 제공되는 APK는 개발용 Debug 빌드이며, Android 9 이상인 ARM64 기기를 대상으로 합니다. APK 다운로드에는 GitHub 로그인이 필요하지 않습니다.  
> 앱에서 새 버전을 확인하고 업데이트를 진행할 수 있으며, 기기 환경에 따라 Android의 설치 허용이나 확인이 필요할 수 있습니다.

## 데이터 저장과 동기화

근무지 이름과 재직 기간은 기기에 저장됩니다. 달력에 등록한 근무는 일반 일정과 같은 방식으로 동기화됩니다. 근무지를 삭제해도 달력에 등록한 일정과 기존 휴가 기록은 유지됩니다.

화면은 기기에 저장된 Firestore 캐시를 먼저 읽습니다. 이미 불러온 데이터는 오프라인에서도 확인하고 수정할 수 있으며, 연결이 복구되면 변경 내용이 서버에 반영됩니다.

| 데이터 | 저장 방식 |
| --- | --- |
| 할 일 등 Firestore에서 관리하는 데이터 | 기기 캐시와 Firebase 서버에 저장 |
| 월급·가계부, 화면 설정 | 기기의 SharedPreferences에 저장 |

다른 기기에서 변경한 할 일은 백그라운드 작업으로 주기적으로 가져옵니다. 작업은 약 15분 간격으로 예약되며, 실제 실행 시점은 Android의 백그라운드 정책에 따라 달라질 수 있습니다.

**기기에만 저장되는 설정과 가계부 데이터는 기기 간 동기화 대상이 아닙니다.** Firestore 데이터 구조는 [FIRESTORE_SCHEMA.md](FIRESTORE_SCHEMA.md)에서 확인할 수 있습니다.

---

## 개발하기

### 기술 스택

| 영역 | 기술 |
| --- | --- |
| 언어 · UI | Kotlin 2.0 · Jetpack Compose · Material 3 |
| 앱 구조 | MVVM · Hilt · Coroutines / Flow |
| 인증 · 데이터 | Firebase Authentication · Cloud Firestore · SharedPreferences |
| 위젯 · 백그라운드 | Glance · WorkManager · AlarmManager |
| 빌드 | Gradle · AGP 8.5 · KSP · Version Catalog |

### 로컬 실행

**준비:** Android Studio, JDK 17, Android SDK 34

```bash
git clone https://github.com/YuInseo/BetterTick.git Daydrift
cd Daydrift

# Debug APK 빌드
./gradlew assembleDebug

# 단위 테스트 및 Lint 검사
./gradlew testDebugUnitTest lintDebug
```

빌드된 APK는 `app/build/outputs/apk/debug/app-debug.apk`에 생성됩니다. Android Studio에서 프로젝트를 열고 `app`을 실행해도 됩니다. Windows에서는 `./gradlew` 대신 `gradlew.bat`을 사용합니다.

<details>
<summary><strong>추가 설정과 빌드 옵션</strong></summary>

- **별도 Firebase 프로젝트:** 저장소의 `app/google-services.json`은 기존 프로젝트용입니다. 자체 환경에서 운영하려면 해당 파일을 교체하고, 인증·Firestore 설정과 Google 로그인 클라이언트 ID 및 서명 지문도 맞춰야 합니다.
- **축소 테스트 빌드:** `./gradlew assembleSmall`로 R8 최적화를 적용한 APK를 만듭니다. Debug와 같은 패키지·서명을 사용합니다.
- **Release 서명:** [keystore.properties.example](keystore.properties.example)과 [RELEASE.md](RELEASE.md)를 참고하세요.

</details>

### 프로젝트 구조

```text
app/src/main/java/com/bettertick/
├── data/          # 데이터 모델, Firebase 연동, 저장소
├── ui/
│   ├── navigation/  # 화면 이동과 공통 내비게이션
│   ├── screens/     # 할 일, 달력, 가계부, 설정 등
│   └── theme/       # 테마, 색상, 앱 설정
├── widget/        # 홈 화면 위젯과 갱신 작업
├── reminder/      # 알림 예약과 처리
├── update/        # 업데이트 확인, 다운로드, 설치
└── overlay/       # 화면 위 빠른 추가
```

단위 테스트는 `app/src/test/`에 있으며, 하위 할 일, 반복 완료, 휴가, 급여, 가계부 등의 계산 로직을 검증합니다.

### 검증과 배포

- **PR 검증:** GitHub Actions에서 Debug 빌드, Lint, 단위 테스트를 실행합니다.
- **APK 배포:** `main`의 앱 변경 사항은 빌드 후 [latest-debug 릴리즈](https://github.com/YuInseo/BetterTick/releases/tag/latest-debug)에 게시됩니다. Markdown 문서만 변경하면 APK 배포는 실행되지 않습니다.
- **앱 업데이트:** 릴리즈의 버전 정보를 확인해 새 APK를 내려받고 설치를 진행합니다.

## 관련 문서

| 문서 | 내용 |
| --- | --- |
| [SECURITY.md](SECURITY.md) | Firebase 보안 규칙·App Check·비공개 서명 전환 |
| [RELEASE.md](RELEASE.md) | 자동 배포와 Release 서명 안내 |
| [FIRESTORE_SCHEMA.md](FIRESTORE_SCHEMA.md) | Firestore 컬렉션과 필드 구조 |
| [CLAUDE.md](CLAUDE.md) | 브랜치, PR, CI와 머지 규칙 |
| [history/](history/) | 기능별 개발 기록 |

---

<div align="center">

**내 하루를 차근차근.**
Daydrift

</div>
