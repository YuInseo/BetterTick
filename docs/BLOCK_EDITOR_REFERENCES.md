# Block editor references

Daydrift's Android editor is implemented in Kotlin/Jetpack Compose. Its slash-command and block-side-menu interaction design references [BlockNote](https://github.com/TypeCellOS/BlockNote), a React/ProseMirror editor. This is an independent native implementation; BlockNote packages and upstream source files are not bundled.

Reviewed upstream revision: `58a40d2f55553110266de6bd644026b863ae5445`.

- [Slash menu documentation](https://www.blocknotejs.org/docs/react/components/suggestion-menus): `/` opens suggestions and subsequent text filters commands.
- [Block side menu documentation](https://www.blocknotejs.org/docs/react/components/side-menu): per-block insertion and block actions.
- [Core slash-menu source](https://github.com/TypeCellOS/BlockNote/blob/58a40d2f55553110266de6bd644026b863ae5445/packages/core/src/extensions/SuggestionMenu/getDefaultSlashMenuItems.ts): empty/trigger-only blocks are converted in place; the cursor continues in an editable block after non-text content.
- [Upstream license notice](https://github.com/TypeCellOS/BlockNote/blob/58a40d2f55553110266de6bd644026b863ae5445/LICENSE.txt): core source is MPL-2.0; XL packages have separate GPL-3.0/commercial terms. Daydrift does not include XL packages.

Implemented native behaviors: filtered Korean/English slash commands, Backspace at a block's start (heading/checklist → text, empty block removed with the caret moved to the end of the block above, otherwise merged into it, a divider above removed), placeholders only in the focused empty block, text/heading/check/divider conversion, insert-after, Enter continuation, empty-checkbox exit, and preservation of per-occurrence scope. This is not a claim of BlockNote API or feature parity. Image and file blocks continue using Daydrift's existing local attachment handling.

## 키보드 블록 바와 블록 종류 (노션식)

노션 모바일의 키보드 위 도구 모음을 참고해 Daydrift 코드로 새로 만들었다. 노션 코드는 쓰지 않았다.

- 블록 종류: 텍스트, 제목1·2·3, 체크리스트, 글머리 기호·번호 목록, 토글 목록, 토글 제목1·2·3, 인용, 콜아웃, 코드, 구분선, 목차, 링크·임베드(YouTube·지도·Figma·Gist·Drive·X 등은 링크 카드로 연다), 이미지·파일.
- 들여쓰기는 블록의 `indent`(0~4)로 저장한다. 토글이 접히면 바로 아래의 더 깊은 블록이 숨는다. 들여쓰기·내어쓰기는 자식 블록도 같이 옮긴다.
- 글자 서식은 본문에 마크다운 표시로 저장하고 편집 중에는 표시를 숨긴다: `**굵게**`, `*기울임*`, `__밑줄__`, `~~취소선~~`, `` `코드` ``, `==형광펜==`, `[링크](주소)`.
- 블록 색은 `color`에 저장한다(`red`는 글자 색, `bg_red`는 배경 색).
- 마크다운 단축 입력: `- `, `* `, `1. `, `# `·`## `·`### `, `[] `, `> `(토글), `" `(인용), ` ``` `(코드), `---`(구분선).
- 실행 취소·다시 실행은 입력이 0.5초 멈출 때마다 문서 전체를 저장해 둔다(최대 100단계).
- 빈 목록 항목에서 Enter를 누르면 한 단계 내어쓰고, 맨 바깥이면 일반 텍스트로 바뀐다. 들여쓴 블록 맨 앞에서 Backspace를 누르면 먼저 내어쓴다.

## 페이지 블록 (하위 페이지)

노션의 하위 페이지처럼 블록 안에서 새 페이지를 만든다. 페이지는 그 할일의 하위 할일(`parentId`)로 저장되고, 블록은 `TaskMemo.pageId`로 그 할일을 가리킨다. 그래서 목록·달력에서도 상위 할일 아래에 보인다.

- 만들기: `/페이지`, 또는 키보드 바 `+` › 페이지. 빈 블록에서 만들면 그 자리가 페이지 블록이 된다.
- 열기: 블록을 누르면 같은 상세 화면이 그 페이지로 위에 열린다. 그 안에서 또 페이지를 만들 수 있다.
- 페이지 제목을 바꾸면 블록의 글자도 같이 바뀐다.
- 블록을 지워도 하위 할일은 지워지지 않는다.

## 표와 데이터베이스 사용

- `/표`는 여러 줄 셀을 직접 편집하는 일반 표다. 열 제목을 눌러 이름을 바꾸고, 표 아래의 `+ 행`과 `+ 열`로 확장한다.
- `/데이터베이스`는 속성이 있는 레코드를 만든다. 행을 누르면 속성과 본문이 열린다. `전체 페이지 데이터베이스`는 데이터베이스가 들어 있는 하위 페이지를 만든다.
- 보기 이름을 누르고 `+ 새 보기`를 선택하면 현재 설정을 복제한다. 보기별로 레이아웃, 표시할 열, 검색과 별도로 적용하는 필터, 정렬 및 그룹을 설정한다. 날짜 속성은 캘린더와 타임라인에 사용하며 두 번째 날짜 속성이 있으면 기간으로 표시한다.
- `/차트`는 직접 넣은 데이터나 연결한 데이터베이스를 개수 또는 숫자 속성 합계로 집계한다. 범례를 누르면 해당 레코드를 펼칠 수 있다. 양식에 제출한 응답은 같은 데이터베이스의 행으로 저장된다.
- 연결된 데이터베이스와 동기화 텍스트는 원본 ID를 참조한다. 다른 페이지에서는 공통 블록을 연결할 수 있으며, 편집은 원본 페이지에서 한다. 원본을 지우면 다시 선택할 수 있다.
- 오디오·동영상은 기기에서 고른 파일이나 HTTPS 미디어 주소를 재생한다. PDF는 파일을 선택하고 페이지를 넘긴다. 기기 파일 접근 권한은 각 기기에서 따로 부여해야 한다.
- LaTeX 수식은 앱에 포함한 KaTeX로 렌더링한다. 외부 임베드는 사용자가 미리보기를 열 때 로드하며, 제공자가 임베드를 차단한 주소는 링크 카드로 열 수 있다.
