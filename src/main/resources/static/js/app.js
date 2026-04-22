function escapeHtml(value) {
    return String(value ?? "")
        .replaceAll("&", "&amp;")
        .replaceAll("<", "&lt;")
        .replaceAll(">", "&gt;")
        .replaceAll('"', "&quot;")
        .replaceAll("'", "&#39;");
}

function renderJob(job) {
    const progress = job.progressPercent ?? 0;
    const action = job.downloadable
        ? `<a class="download-link" href="/files/${job.id}">Скачать файл</a>`
        : `<span class="muted small">${escapeHtml(job.createdAt ?? "")}</span>`;
    const error = job.errorMessage
        ? `<p class="field-error">${escapeHtml(job.errorMessage)}</p>`
        : "";

    return `
        <article class="job-card" data-status="${escapeHtml(job.status)}">
            <div class="job-main">
                <div>
                    <h3>${escapeHtml(job.outputFileName || job.sourceUrl)}</h3>
                    <p class="muted small">${escapeHtml(job.mode)} / ${escapeHtml(job.quality)}</p>
                </div>
                <span class="status-pill">${escapeHtml(job.status)}</span>
            </div>
            <div class="progress-block">
                <div class="progress-bar">
                    <span style="width:${progress}%"></span>
                </div>
                <p class="muted small">${escapeHtml(job.progressMessage || "Нет статуса")}</p>
            </div>
            ${error}
            <div class="job-actions">${action}</div>
        </article>
    `;
}

async function refreshJobs() {
    const jobsNode = document.getElementById("jobs");
    if (!jobsNode) {
        return;
    }

    try {
        const response = await fetch("/api/jobs", {
            headers: {
                "X-Requested-With": "XMLHttpRequest"
            }
        });
        if (!response.ok) {
            return;
        }

        const jobs = await response.json();
        const emptyNode = document.getElementById("jobs-empty");

        if (!Array.isArray(jobs) || jobs.length === 0) {
            jobsNode.innerHTML = "";
            if (emptyNode) {
                emptyNode.hidden = false;
            }
            return;
        }

        jobsNode.innerHTML = jobs.map(renderJob).join("");
        if (emptyNode) {
            emptyNode.hidden = true;
        }
    } catch (error) {
        console.error("Cannot refresh jobs", error);
    }
}

window.addEventListener("DOMContentLoaded", () => {
    refreshJobs();
    window.setInterval(refreshJobs, 3000);
});
