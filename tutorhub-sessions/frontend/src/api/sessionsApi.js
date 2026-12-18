async function parseResponse(res) {
  const data = await res.json().catch(() => ({}));
  if (!res.ok) {
    throw new Error(data.error || `Request failed (${res.status})`);
  }
  return data;
}

export async function fetchHealth() {
  return parseResponse(await fetch("/api/health"));
}

export async function fetchTutors() {
  return parseResponse(await fetch("/api/tutors"));
}

export async function fetchStudents() {
  return parseResponse(await fetch("/api/students"));
}

export async function fetchSessions({ status = "", studentId = "" } = {}, signal) {
  const params = new URLSearchParams();
  if (status) params.set("status", status);
  if (studentId) params.set("studentId", studentId);
  const query = params.toString();
  return parseResponse(await fetch(`/api/sessions${query ? `?${query}` : ""}`, { signal }));
}

export async function fetchSessionReport(from, to) {
  const query = new URLSearchParams({ from, to });
  return parseResponse(await fetch(`/api/sessions/report?${query}`));
}

export async function confirmSession(id) {
  return parseResponse(await fetch(`/api/sessions/${id}/confirm`, { method: "PATCH" }));
}

export async function completeSession(id, payload) {
  return parseResponse(await fetch(`/api/sessions/${id}/complete`, {
    method: "PATCH",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify(payload),
  }));
}

export async function fetchCompletionPreview(id, actualHours, signal) {
  const params = new URLSearchParams();
  if (actualHours !== "") params.set("actualHours", actualHours);
  const query = params.toString();
  return parseResponse(await fetch(`/api/sessions/${id}/completion-preview${query ? `?${query}` : ""}`, { signal }));
}

export async function fetchExtensionHistory(id, signal) {
  return parseResponse(await fetch(`/api/sessions/${id}/extensions`, { signal }));
}

export async function extendSession(id, extraHours) {
  return parseResponse(await fetch(`/api/sessions/${id}/extensions`, {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify({ extraHours }),
  }));
}

export async function createSession(payload) {
  return parseResponse(
    await fetch("/api/sessions", {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify(payload),
    })
  );
}
