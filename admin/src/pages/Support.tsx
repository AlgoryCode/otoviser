import { useState } from "react";
import { ChatCircleText } from "@phosphor-icons/react";
import { api } from "../lib/api";
import { useLoad } from "../lib/hooks";
import type { SupportStatus, SupportTicket } from "../lib/types";
import { Badge, NoteDialog, PageHeader, State, Tabs } from "../components";
import { formatDate, supportTopicLabel } from "../lib/labels";

type Filter = SupportStatus | "ALL";

/** "Sorun bildir" messages from the app; answering closes the ticket and notifies the user. */
export default function Support() {
  const [filter, setFilter] = useState<Filter>("OPEN");
  const [answering, setAnswering] = useState<SupportTicket | null>(null);
  const list = useLoad(() => api<SupportTicket[]>(filter === "ALL" ? "/admin/support" : `/admin/support?status=${filter}`), [filter]);

  return (
    <>
      <PageHeader title="Destek" subtitle="Uygulamadan gelen hata, şikayet ve öneriler" />
      <div className="toolbar">
        <Tabs<Filter> value={filter} onChange={setFilter} options={[
          { value: "OPEN", label: "Açık" },
          { value: "RESOLVED", label: "Yanıtlanan" },
          { value: "ALL", label: "Tümü" },
        ]} />
      </div>
      <State loading={list.loading} error={list.error} empty={!list.data?.length}>
        <div className="cards">
          {list.data?.map((t) => (
            <article key={t.id} className="card report">
              <div className="card-head">
                <div className="row">
                  <Badge tone={t.topic === "APP_BUG" ? "red" : t.topic === "SUGGESTION" ? "green" : "amber"}>{supportTopicLabel[t.topic]}</Badge>
                  {t.userRole && <Badge tone="gray">{t.userRole === "PROVIDER" ? "İşletme" : "Araç sahibi"}</Badge>}
                  {t.status === "RESOLVED" && <Badge tone="green">Yanıtlandı</Badge>}
                </div>
                <small className="muted">#{t.id} · {formatDate(t.createdAt)}</small>
              </div>
              <p style={{ whiteSpace: "pre-wrap" }}>{t.message}</p>
              <p className="small muted">
                {t.userName ? <>{t.userName} ({t.userEmail})</> : "Silinmiş hesap"}
                {t.platform && <> · {t.platform === "IOS" ? "iOS" : "Android"} {t.appVersion}</>}
              </p>
              {t.adminNote && <p className="small"><strong>Yanıt:</strong> {t.adminNote}</p>}
              {t.status === "OPEN" && (
                <div className="actions">
                  <button className="btn ghost sm" onClick={() => setAnswering(t)}><ChatCircleText size={15} /> Yanıtla ve kapat</button>
                </div>
              )}
            </article>
          ))}
        </div>
      </State>
      {answering && (
        <NoteDialog title="Yanıtla ve kapat" label="Yanıt (kullanıcıya bildirim olarak gider)" confirm="Gönder" required
          onClose={() => setAnswering(null)}
          onSubmit={async (answer) => {
            await api(`/admin/support/${answering.id}/resolve`, "PUT", { answer });
            await list.reload();
          }} />
      )}
    </>
  );
}
