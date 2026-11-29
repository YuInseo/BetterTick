import { useState } from "react";
import { signInWithEmailAndPassword, type Auth } from "firebase/auth";

export const configKey = "bettertick.desktop.firebase.web.v1";
type WebConfig = {
  apiKey: string;
  authDomain: string;
  projectId: string;
  appId: string;
};
export function readWebConfig(value: string): WebConfig | undefined {
  try {
    const { apiKey, authDomain, projectId, appId } = JSON.parse(value);
    if (
      [apiKey, authDomain, projectId, appId].every(
        (v) => typeof v === "string" && v.length > 0,
      ) &&
      projectId === "bettertick" &&
      authDomain === "bettertick.firebaseapp.com" &&
      /^1:[0-9]+:web:/.test(appId)
    )
      return { apiKey, authDomain, projectId, appId };
  } catch {
    /* Local mode stays available until a valid project configuration is supplied. */
  }
}

export function CloudAccount({
  auth,
  report,
}: {
  auth: Auth | null;
  report: (error: string) => void;
}) {
  const [email, setEmail] = useState(""),
    [password, setPassword] = useState(""),
    [config, setConfig] = useState("");
  const [busy, setBusy] = useState(false);
  if (!auth)
    return (
      <form
        onSubmit={(e) => {
          e.preventDefault();
          const parsed = readWebConfig(config);
          if (!parsed)
            return report(
              "bettertick 프로젝트의 Firebase 웹 앱 구성 JSON을 확인하세요.",
            );
          localStorage.setItem(configKey, JSON.stringify(parsed));
          location.reload();
        }}
      >
        <label>
          모바일 프로젝트의 Firebase 웹 앱 구성
          <textarea
            aria-label="Firebase 웹 앱 구성 JSON"
            value={config}
            onChange={(e) => setConfig(e.target.value)}
            required
          />
        </label>
        <button type="submit">동기화 설정 저장</button>
      </form>
    );
  return (
    <form
      onSubmit={async (e) => {
        e.preventDefault();
        setBusy(true);
        try {
          await signInWithEmailAndPassword(auth, email.trim(), password);
        } catch (err) {
          report("로그인 실패 · " + String(err));
        } finally {
          setBusy(false);
        }
      }}
    >
      <input
        aria-label="이메일"
        type="email"
        autoComplete="username"
        value={email}
        onChange={(e) => setEmail(e.target.value)}
        required
      />
      <input
        aria-label="비밀번호"
        type="password"
        autoComplete="current-password"
        value={password}
        onChange={(e) => setPassword(e.target.value)}
        required
      />
      <button type="submit" disabled={busy}>
        모바일 계정으로 로그인
      </button>
    </form>
  );
}
