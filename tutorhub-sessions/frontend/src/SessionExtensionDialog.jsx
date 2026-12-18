import { useEffect, useRef, useState } from "react";
import { extendSession, fetchExtensionHistory } from "./api/sessionsApi";

const CLOSING_MINUTES = 21 * 60;

function minutesAt(time) {
  const [hours, minutes] = time.split(":").map(Number);
  return hours * 60 + minutes;
}

function formatTime(minutes) {
  const hours = String(Math.floor(minutes / 60)).padStart(2, "0");
  return `${hours}:${String(minutes % 60).padStart(2, "0")}`;
}

export function canExtendSession(session, today) {
  return Boolean(today) && session.sessionDate >= today
    && (session.status === "PENDING" || session.status === "CONFIRMED")
    && session.extensionCount < 2
    && minutesAt(session.endTime) + 60 <= CLOSING_MINUTES;
}

export default function SessionExtensionDialog({ session, mode, formatMoney, onClose, onExtended }) {
  const dialog = useRef(null);
  const submitting = useRef(false);
  const [extraHours, setExtraHours] = useState(1);
  const [pending, setPending] = useState(false);
  const [error, setError] = useState("");
  const [history, setHistory] = useState(null);
  const endMinutes = minutesAt(session.endTime);
  const proposedEnd = endMinutes + extraHours * 60;
  const isHistory = mode === "history";

  useEffect(() => {
    const element = dialog.current;
    element.showModal();
    return () => element.close();
  }, []);

  useEffect(() => {
    if (!isHistory) return;
    const request = new AbortController();
    fetchExtensionHistory(session.id, request.signal)
      .then(({ history }) => {
        if (!request.signal.aborted) setHistory(history);
      })
      .catch((err) => {
        if (!request.signal.aborted) setError(err.message);
      });
    return () => request.abort();
  }, [isHistory, session.id]);

  async function handleSubmit(event) {
    event.preventDefault();
    if (submitting.current || proposedEnd > CLOSING_MINUTES) return;
    submitting.current = true;
    setPending(true);
    setError("");
    try {
      onExtended(await extendSession(session.id, extraHours));
    } catch (err) {
      setError(err.message);
      setPending(false);
      submitting.current = false;
    }
  }

  return (
    <dialog
      className="card extension-dialog"
      ref={dialog}
      aria-labelledby="extension-dialog-title"
      onCancel={(event) => {
        event.preventDefault();
        if (!submitting.current) onClose();
      }}
    >
      <h3 id="extension-dialog-title">{isHistory ? "Lịch sử thêm giờ" : "Thêm giờ"} · Buổi #{session.id}</h3>
      {error && <div className="banner err" role="alert">{error}</div>}
      {isHistory ? (
        <>
          {history === null && !error && <p role="status">Đang tải lịch sử…</p>}
          {history?.length === 0 && session.extensionCount === 0 && <p>Buổi học chưa có lần thêm giờ nào.</p>}
          {history && history.length < session.extensionCount && (
            <p role="status">
              Có {session.extensionCount - history.length} lần thêm giờ chưa có bản ghi chi tiết.
              Tổng phí thêm giờ đã lưu: {formatMoney(session.extensionFee)}.
            </p>
          )}
          {history?.length > 0 && (
            <table>
              <thead>
                <tr><th>Giờ cũ</th><th>Giờ mới</th><th>Số giờ thêm</th><th>Phí</th><th>Ngày thực hiện</th></tr>
              </thead>
              <tbody>
                {history.map((entry) => (
                  <tr key={entry.id}>
                    <td>{entry.oldEndTime}</td><td>{entry.newEndTime}</td><td>{entry.extraHours}</td>
                    <td>{formatMoney(entry.fee)}</td><td>{entry.extendedDate}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          )}
          <div className="action-row">
            <button type="button" className="secondary" onClick={onClose}>Đóng</button>
          </div>
        </>
      ) : (
        <form onSubmit={handleSubmit}>
          <p>Giờ kết thúc hiện tại: <strong>{session.endTime}</strong></p>
          <label>
            Số giờ thêm{" "}
            <select
              value={extraHours}
              disabled={pending}
              onChange={(event) => setExtraHours(Number(event.target.value))}
            >
              <option value={1}>1 giờ</option>
              <option value={2} disabled={endMinutes + 120 > CLOSING_MINUTES}>2 giờ</option>
            </select>
          </label>
          <p>Giờ kết thúc dự kiến: <strong>{formatTime(proposedEnd)}</strong></p>
          <div className="action-row">
            <button type="button" className="secondary" disabled={pending} onClick={onClose}>Hủy</button>
            <button type="submit" disabled={pending || proposedEnd > CLOSING_MINUTES}>
              {pending ? "Đang thêm giờ…" : "Xác nhận"}
            </button>
          </div>
        </form>
      )}
    </dialog>
  );
}
