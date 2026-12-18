import { useEffect, useRef, useState } from "react";
import { completeSession, fetchCompletionPreview } from "./api/sessionsApi";

export default function SessionCompletionDialog({ session, formatMoney, onClose, onCompleted }) {
  const dialog = useRef(null);
  const submitting = useRef(false);
  const [actualHours, setActualHours] = useState(String(session.hours));
  const [pointsUsed, setPointsUsed] = useState("0");
  const [pending, setPending] = useState(false);
  const [error, setError] = useState("");
  const [previewState, setPreviewState] = useState(null);
  const [result, setResult] = useState(null);
  const hours = actualHours === "" ? session.hours : Number(actualHours);
  const validHours = Number.isInteger(hours) && hours >= 1 && hours <= session.hours;
  const currentPreview = previewState?.input === actualHours ? previewState : null;
  const preview = currentPreview?.data;
  const requestedPoints = Number(pointsUsed);
  const validEstimate = preview && Number.isSafeInteger(requestedPoints)
    && requestedPoints >= 0 && requestedPoints <= preview.maxPoints;
  const discount = validEstimate ? requestedPoints * preview.pointValue : null;
  const amountDue = validEstimate ? preview.adjustedTotal - discount : null;

  useEffect(() => {
    const element = dialog.current;
    element.showModal();
    return () => element.close();
  }, []);

  useEffect(() => {
    if (!validHours || result) return;
    const request = new AbortController();
    setPreviewState(null);
    fetchCompletionPreview(session.id, actualHours === "" ? "" : String(hours), request.signal)
      .then((data) => {
        if (!request.signal.aborted) setPreviewState({ input: actualHours, data });
      })
      .catch((err) => {
        if (!request.signal.aborted) setPreviewState({ input: actualHours, error: err.message });
      });
    return () => request.abort();
  }, [actualHours, hours, result, session.id, validHours]);

  async function handleSubmit(event) {
    event.preventDefault();
    if (submitting.current || !preview) return;
    submitting.current = true;
    setPending(true);
    setError("");
    try {
      const response = await completeSession(session.id, {
        actualHours: actualHours === "" ? undefined : hours,
        pointsUsed: requestedPoints,
      });
      setResult(response);
      onCompleted(response);
    } catch (err) {
      setError(err.message);
    } finally {
      setPending(false);
      submitting.current = false;
    }
  }

  return (
    <dialog
      className="card extension-dialog"
      ref={dialog}
      aria-labelledby="completion-dialog-title"
      onCancel={(event) => {
        event.preventDefault();
        if (!submitting.current) onClose();
      }}
    >
      <h3 id="completion-dialog-title">Hoàn thành buổi #{session.id}</h3>
      <dl className="completion-summary">
        <dt>Gia sư</dt><dd>{session.tutor.name}</dd>
        <dt>Học viên</dt><dd>{session.student.name}</dd>
        <dt>Số giờ đăng ký</dt><dd>{session.hours} giờ</dd>
        <dt>Giá buổi</dt><dd>{formatMoney(session.price)}</dd>
        <dt>Phí thêm giờ</dt><dd>{formatMoney(session.extensionFee)}</dd>
        <dt>Tiền ban đầu</dt><dd>{formatMoney(session.price + session.extensionFee)}</dd>
      </dl>
      {(error || currentPreview?.error) && <div className="banner err" role="alert">{error || currentPreview.error}</div>}
      {result ? (
        <>
          <div className="banner ok" role="status">
            {result.session.actualHours < result.session.hours
              ? `Đã hoàn thành buổi rút ngắn · thực học ${result.session.actualHours}/${result.session.hours} giờ.`
              : `Đã hoàn thành buổi học · thực học ${result.session.actualHours} giờ.`}
          </div>
          <dl className="completion-summary">
            <dt>Số giờ thực học</dt><dd>{result.session.actualHours} giờ</dd>
            <dt>Tiền điều chỉnh</dt><dd>{formatMoney(result.session.adjustedTotal)}</dd>
            <dt>Điểm sử dụng</dt><dd>{result.session.pointsUsed}</dd>
            <dt>Tiền giảm</dt><dd>{formatMoney(result.session.adjustedTotal - result.session.paidAmount)}</dd>
            <dt>Thực trả</dt><dd>{formatMoney(result.session.paidAmount)}</dd>
            <dt>Điểm tích lũy</dt><dd>{result.session.pointsEarned}</dd>
            <dt>Điểm còn lại</dt><dd>{result.studentPoints}</dd>
          </dl>
          <button type="button" className="secondary" onClick={onClose}>Đóng</button>
        </>
      ) : (
        <form onSubmit={handleSubmit}>
          <p>
            <label>
              Số giờ thực học{" "}
              <input
                type="number" min="1" max={session.hours} step="1" value={actualHours} disabled={pending}
                onChange={(event) => {
                  setActualHours(event.target.value);
                  setPreviewState(null);
                  setError("");
                }}
              />
            </label>
          </p>
          <p>
            <label>
              Điểm sử dụng{" "}
              <input
                type="number" min="0" step="1" value={pointsUsed} disabled={pending}
                onChange={(event) => {
                  setPointsUsed(event.target.value);
                  setError("");
                }}
              />
            </label>
          </p>
          {validHours && !currentPreview && <p role="status">Đang tính dự kiến…</p>}
          <dl className="completion-summary">
            <dt>Tổng tiền sau điều chỉnh</dt><dd>{preview ? formatMoney(preview.adjustedTotal) : "—"}</dd>
            <dt>Điểm học viên hiện có</dt><dd>{preview?.studentPoints ?? session.student.points}</dd>
            <dt>Điểm tối đa được sử dụng</dt><dd>{preview?.maxPoints ?? "—"}</dd>
            <dt>Tiền giảm dự kiến</dt><dd>{validEstimate ? formatMoney(discount) : "—"}</dd>
            <dt>Số tiền thực trả dự kiến</dt><dd>{validEstimate ? formatMoney(amountDue) : "—"}</dd>
            <dt>Điểm tích lũy dự kiến</dt><dd>{validEstimate ? Math.floor(amountDue / preview.rewardThreshold) : "—"}</dd>
          </dl>
          {actualHours !== "" && Number(actualHours) < session.hours && (
            <p role="status">Buổi rút ngắn · thực học {actualHours}/{session.hours} giờ.</p>
          )}
          <div className="action-row">
            <button type="button" className="secondary" disabled={pending} onClick={onClose}>Hủy</button>
            <button type="submit" disabled={pending || !preview}>{pending ? "Đang hoàn thành…" : "Hoàn thành"}</button>
          </div>
        </form>
      )}
    </dialog>
  );
}
