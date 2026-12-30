(async function () {
  const status = document.getElementById("status");
  const files = document.getElementById("files");
  try {
    const response = await fetch("/api/files");
    if (!response.ok) throw new Error("This page is not connected to a SHAREPRO sender.");
    const items = await response.json();
    status.textContent = items.length ? `${items.length} file(s) available` : "No files are currently being shared.";
    for (const item of items) {
      const link = document.createElement("a");
      link.className = "file";
      link.href = `/api/file/${item.id}`;
      link.download = item.name;
      link.textContent = `⬇  ${item.name}`;
      files.appendChild(link);
    }
  } catch (error) {
    status.textContent = error.message;
  }
})();
