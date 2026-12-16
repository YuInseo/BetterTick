package com.bettertick.recorder

/** null means ineligible; 0 is prioritized over the normal local backup queue. */
internal fun backupPriority(destination: String?, account: String, allowRegularBackup: Boolean): Int? =
    if (destination != null) {
        if (destination == account) 0 else null
    } else {
        if (allowRegularBackup) 1 else null
    }

internal fun verifiedDriveCopy(localSize: Long, localMd5: String, remoteSize: Long?, remoteMd5: String?): Boolean =
    localSize > 0 && localSize == remoteSize && localMd5.isNotBlank() &&
        remoteMd5.equals(localMd5, ignoreCase = true)

internal fun driveApiFailureMessage(code: Int, reason: String?): String = when (reason) {
    "SERVICE_DISABLED", "accessNotConfigured" ->
        "이 프로젝트에서 Google Drive API를 사용 설정해 주세요. 녹음은 휴대폰에 남아 있어요."
    "ACCESS_TOKEN_SCOPE_INSUFFICIENT", "insufficientPermissions" ->
        "드라이브 권한이 부족해요. 연결을 다시 시도해 주세요."
    "domainPolicy" -> "이 Google 계정의 조직 정책이 드라이브 앱 접근을 막고 있어요."
    else -> if (code == 403) "드라이브가 요청을 거절했어요 (403). API 설정과 연결 계정을 확인해 주세요."
        else "드라이브 요청에 실패했어요 ($code)."
}
