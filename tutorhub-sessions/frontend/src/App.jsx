import { useEffect, useRef, useState } from "react";
import { confirmSession, createSession, fetchHealth, fetchSessions, fetchStudents, fetchTutors } from "./api/sessionsApi";
import SessionExtensionDialog, { canExtendSession } from "./SessionExtensionDialog";
import SessionCompletionDialog from "./SessionCompletionDialog";
import SessionReport from "./SessionReport";

const INITIAL_FORM = {
  tutorId: "1",
  studentId: "1",
  sessionDate: "2026-12-29",
  startTime: "10:00",
  hours: "1",
};

const STATUS_LABELS = {
  PENDING: "Chờ xác nhận",
  CONFIRMED: "Đã xác nhận",
  COMPLETED: "Đã học xong",
  CANCELLED: "Đã huỷ",
};

const money = (value) => `${Number(value || 0).toLocaleString("vi-VN")} VND`;
const LOADING_SESSION_LIST = { sessions: [], loading: true, error: null };

export default function App() {
  const [today, setToday] = useState("");
  const [tutors, setTutors] = useState([]);
  const [students, setStudents] = useState([]);
  const [sessionList, setSessionList] = useState(LOADING_SESSION_LIST);
  const [listRevision, setListRevision] = useState(0);
  const [form, setForm] = useState(INITIAL_FORM);
  const [filters, setFilters] = useState({ status: "", studentId: "" });
  const [banner, setBanner] = useState(null);
  const [confirmingIds, setConfirmingIds] = useState([]);
  const pendingConfirmations = useRef(new Set());
  const [activeDialog, setActiveDialog] = useState(null);

  useEffect(() => {
    fetchHealth()
      .then(({ today }) => setToday(today))
      .catch((err) => setBanner({ type: "err", text: err.message }));
    fetchTutors()
      .then(({ tutors }) => setTutors(tutors))
      .catch((err) => setBanner({ type: "err", text: err.message }));
    fetchStudents()
      .then(({ students }) => setStudents(students))
      .catch((err) => setBanner({ type: "err", text: err.message }));
  }, []);

  useEffect(() => {
    const request = new AbortController();
    setSessionList(LOADING_SESSION_LIST);
    fetchSessions(filters, request.signal)
      .then(({ sessions }) => {
        if (!request.signal.aborted) {
          setSessionList({ sessions, loading: false, error: null });
        }
      })
      .catch((err) => {
        if (!request.signal.aborted) {
          setSessionList({ sessions: [], loading: false, error: err.message });
        }
      });
    return () => request.abort();
  }, [filters, listRevision]);

  async function handleCreate(event) {
    event.preventDefault();
    try {
      const data = await createSession({
        ...form,
        tutorId: Number(form.tutorId),
        studentId: Number(form.studentId),
        hours: Number(form.hours),
      });
      setBanner({ type: "ok", text: `Đã đặt buổi #${data.session.id}` });
      setForm(INITIAL_FORM);
      setListRevision((revision) => revision + 1);
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    }
  }

  async function handleConfirm(id) {
    if (pendingConfirmations.current.has(id)) return;
    pendingConfirmations.current.add(id);
    setConfirmingIds([...pendingConfirmations.current]);
    setBanner(null);
    try {
      await confirmSession(id);
      setBanner({ type: "ok", text: `Đã xác nhận buổi #${id}` });
      setSessionList(LOADING_SESSION_LIST);
      setListRevision((revision) => revision + 1);
    } catch (err) {
      setBanner({ type: "err", text: err.message });
    } finally {
      pendingConfirmations.current.delete(id);
      setConfirmingIds([...pendingConfirmations.current]);
    }
  }

  function changeFilter(field, value) {
    setFilters((current) => ({ ...current, [field]: value }));
  }

  function handleExtended({ session, fee }) {
    setActiveDialog(null);
    setBanner({ type: "ok", text: `Đã thêm giờ cho buổi #${session.id}. Phí lần này: ${money(fee)}.` });
    setSessionList(LOADING_SESSION_LIST);
    setListRevision((revision) => revision + 1);
  }

  function handleCompleted({ session, studentPoints }) {
    setStudents((current) => current.map((student) => (
      student.id === session.student.id ? { ...student, points: studentPoints } : student
    )));
    setListRevision((revision) => revision + 1);
  }

  return (
    <div>
      <h1>TutorHub</h1>
      <div className="meta">Quản lý buổi học gia sư · Ngày hệ thống: {today || "..."}</div>
      <nav className="meta" aria-label="Điều hướng"><a href="#session-report">Báo cáo buổi học</a></nav>

      {banner && <div className={`banner ${banner.type}`} role={banner.type === "err" ? "alert" : "status"}>{banner.text}</div>}

      <div className="card">
        <h3>Đặt buổi học</h3>
        <form className="form-grid" onSubmit={handleCreate}>
          <select value={form.tutorId} onChange={(e) => setForm({ ...form, tutorId: e.target.value })}>
            {tutors.map((tutor) => (
              <option key={tutor.id} value={tutor.id}>
                {tutor.name} - {tutor.subject} ({money(tutor.hourlyRate)}/giờ)
              </option>
            ))}
          </select>
          <select value={form.studentId} onChange={(e) => setForm({ ...form, studentId: e.target.value })}>
            {students.map((student) => (
              <option key={student.id} value={student.id}>{student.name}</option>
            ))}
          </select>
          <span />
          <label>
            Ngày học <input type="date" value={form.sessionDate} onChange={(e) => setForm({ ...form, sessionDate: e.target.value })} />
          </label>
          <label>
            Giờ bắt đầu <input value={form.startTime} onChange={(e) => setForm({ ...form, startTime: e.target.value })} />
          </label>
          <label>
            Số giờ{" "}
            <select value={form.hours} onChange={(e) => setForm({ ...form, hours: e.target.value })}>
              <option value="1">1</option>
              <option value="2">2</option>
              <option value="3">3</option>
            </select>
          </label>
          <button type="submit">Đặt buổi</button>
        </form>
      </div>

      <div className="card">
        <div className="filter-row">
          <select aria-label="Lọc theo trạng thái" value={filters.status} onChange={(e) => changeFilter("status", e.target.value)}>
            <option value="">Tất cả trạng thái</option>
            {Object.entries(STATUS_LABELS).map(([value, label]) => (
              <option key={value} value={value}>{label}</option>
            ))}
          </select>
          <select aria-label="Lọc theo học viên" value={filters.studentId} onChange={(e) => changeFilter("studentId", e.target.value)}>
            <option value="">Tất cả học viên</option>
            {students.map((student) => (
              <option key={student.id} value={student.id}>{student.name}</option>
            ))}
          </select>
        </div>
        {sessionList.loading && <p role="status">Đang tải danh sách buổi học…</p>}
        {sessionList.error && <div className="banner err" role="alert">{sessionList.error}</div>}
        {!sessionList.loading && !sessionList.error && sessionList.sessions.length === 0 && (
          <p role="status">Không có buổi học phù hợp.</p>
        )}
        {sessionList.sessions.length > 0 && (
          <table>
            <thead>
              <tr>
                <th>ID</th><th>Gia sư</th><th>Học viên</th><th>Ngày học</th><th>Giờ</th><th>Tiền</th><th>Trạng thái</th><th>Thao tác</th>
              </tr>
            </thead>
            <tbody>
              {sessionList.sessions.map((session) => (
                <tr key={session.id}>
                  <td>{session.id}</td>
                  <td>{session.tutor?.name}</td>
                  <td>{session.student?.name}</td>
                  <td>{session.sessionDate}</td>
                  <td>
                    {session.startTime} – {session.endTime} ({session.hours} giờ)
                    {session.status === "COMPLETED" && session.actualHours != null && session.actualHours < session.hours && (
                      <small className="extension-summary">Rút ngắn · thực học {session.actualHours}/{session.hours} giờ</small>
                    )}
                  </td>
                  <td>
                    {money(session.status === "COMPLETED" ? session.paidAmount : session.price + session.extensionFee)}
                    {session.extensionCount > 0 && (
                      <small className="extension-summary">
                        {session.extensionCount} lần thêm · Phí thêm giờ: {money(session.extensionFee)}
                      </small>
                    )}
                  </td>
                  <td>{STATUS_LABELS[session.status] || session.status}</td>
                  <td>
                    <div className="action-row">
                      {today && session.status === "PENDING" && session.sessionDate >= today && (
                        <button
                          type="button"
                          disabled={confirmingIds.includes(session.id)}
                          onClick={() => handleConfirm(session.id)}
                        >
                          {confirmingIds.includes(session.id) ? "Đang xác nhận…" : "Xác nhận"}
                        </button>
                      )}
                      {canExtendSession(session, today) && (
                        <button type="button" onClick={() => setActiveDialog({ session, mode: "extend" })}>
                          Thêm giờ
                        </button>
                      )}
                      {today && session.status === "CONFIRMED" && session.sessionDate <= today && (
                        <button type="button" onClick={() => setActiveDialog({ session, mode: "complete" })}>
                          Hoàn thành
                        </button>
                      )}
                      <button type="button" className="secondary" onClick={() => setActiveDialog({ session, mode: "history" })}>
                        Xem lịch sử
                      </button>
                    </div>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        )}
      </div>
      <SessionReport formatMoney={money} />
      {activeDialog?.mode === "complete" && (
        <SessionCompletionDialog
          session={activeDialog.session}
          formatMoney={money}
          onClose={() => setActiveDialog(null)}
          onCompleted={handleCompleted}
        />
      )}
      {activeDialog && activeDialog.mode !== "complete" && (
        <SessionExtensionDialog
          {...activeDialog}
          formatMoney={money}
          onClose={() => setActiveDialog(null)}
          onExtended={handleExtended}
        />
      )}
    </div>
  );
}
