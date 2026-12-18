import { useRef, useState } from "react";
import { fetchSessionReport } from "./api/sessionsApi";

export default function SessionReport({ formatMoney }) {
  const [report, setReport] = useState(null);
  const [error, setError] = useState("");
  const [pending, setPending] = useState(false);
  const loading = useRef(false);

  async function handleSubmit(event) {
    event.preventDefault();
    if (loading.current) return;
    const form = new FormData(event.currentTarget);
    loading.current = true;
    setPending(true);
    setReport(null);
    setError("");
    try {
      setReport(await fetchSessionReport(form.get("from"), form.get("to")));
    } catch (err) {
      setError(err.message);
    } finally {
      loading.current = false;
      setPending(false);
    }
  }

  function clearResult() {
    setReport(null);
    setError("");
  }

  return (
    <section id="session-report" className="card" aria-labelledby="session-report-heading">
      <h3 id="session-report-heading">Báo cáo buổi học</h3>
      <form className="form-grid" onSubmit={handleSubmit} onChange={clearResult}>
        <label>Từ ngày <input type="date" name="from" required disabled={pending} /></label>
        <label>Đến ngày <input type="date" name="to" required disabled={pending} /></label>
        <button type="submit" disabled={pending}>Xem báo cáo</button>
      </form>
      {pending && <p role="status">Đang tải báo cáo…</p>}
      {error && <p className="banner err" role="alert">{error}</p>}
      {report && (
        <>
          {report.completedCount === 0 && report.cancelledCount === 0 && (
            <p role="status">Không có buổi hoàn thành hoặc đã hủy trong khoảng ngày này.</p>
          )}
          <table aria-label="Kết quả báo cáo">
            <thead>
              <tr><th>Đã hoàn thành</th><th>Đã hủy</th><th>Tỷ lệ hủy</th><th>Doanh thu</th></tr>
            </thead>
            <tbody>
              <tr>
                <td>{report.completedCount}</td><td>{report.cancelledCount}</td>
                <td>{report.cancellationRate}%</td><td>{formatMoney(report.revenue)}</td>
              </tr>
            </tbody>
          </table>
        </>
      )}
    </section>
  );
}
