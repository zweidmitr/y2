function escapeHtml(value) {
    return String(value ?? "")
        .replaceAll("&", "&amp;")
        .replaceAll("<", "&lt;")
        .replaceAll(">", "&gt;")
        .replaceAll('"', "&quot;")
        .replaceAll("'", "&#39;");
}

function renderRetryForm(jobId) {
    const csrfToken = document.querySelector('meta[name="_csrf"]')?.content ?? "";
    const csrfParameter = document.querySelector('meta[name="_csrf_parameter"]')?.content ?? "_csrf";
    return `
        <form action="/download/${jobId}/retry" method="post">
            <input type="hidden" name="${escapeHtml(csrfParameter)}" value="${escapeHtml(csrfToken)}">
            <button class="ghost-button small-button" type="submit">Скачать еще раз</button>
        </form>
    `;
}

function renderJob(job) {
    const progress = job.progressPercent ?? 0;
    const mediaInfo = job.mediaInfo
        ? `<p class="muted small">${escapeHtml(job.mediaInfo)}</p>`
        : "";
    let action = `<span class="muted small">${escapeHtml(job.createdAtLabel ?? "")}</span>`;
    action = "";
    if (job.downloadable) {
        action = `<a class="download-link" href="/files/${job.id}">Скачать аудио</a>`;
    } else if (job.repeatable) {
        action = renderRetryForm(job.id);
    }
    const error = job.errorMessage
        ? `<p class="field-error">${escapeHtml(job.errorMessage)}</p>`
        : "";

    return `
        <article class="job-card" data-status="${escapeHtml(job.status)}">
            <div class="job-main">
                <div>
                    <h3>${escapeHtml(job.displayTitle || job.outputFileName || job.sourceUrl)}</h3>
                    ${mediaInfo}
                </div>
                <span class="status-pill">${escapeHtml(job.statusLabel || job.status)}</span>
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

function updateHistoryToggle(jobs) {
    const jobsNode = document.getElementById("jobs");
    const toggle = document.getElementById("jobs-toggle");
    if (!jobsNode || !toggle) {
        return;
    }

    if (!Array.isArray(jobs) || jobs.length <= 3) {
        toggle.hidden = true;
        jobsNode.classList.remove("collapsed");
        return;
    }

    toggle.hidden = false;
    toggle.textContent = jobsNode.classList.contains("collapsed") ? "Показать все" : "Скрыть";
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
            updateHistoryToggle(jobs);
            return;
        }

        jobsNode.innerHTML = jobs.map((job, index) => {
            const hiddenAttr = index >= 3 ? ' data-hidden="true"' : "";
            return renderJob(job).replace("<article ", `<article${hiddenAttr} `);
        }).join("");
        if (emptyNode) {
            emptyNode.hidden = true;
        }
        updateHistoryToggle(jobs);
    } catch (error) {
        console.error("Cannot refresh jobs", error);
    }
}

window.addEventListener("DOMContentLoaded", () => {
    const toggle = document.getElementById("jobs-toggle");
    const jobsNode = document.getElementById("jobs");
    if (toggle && jobsNode) {
        toggle.addEventListener("click", () => {
            jobsNode.classList.toggle("collapsed");
            toggle.textContent = jobsNode.classList.contains("collapsed") ? "Показать все" : "Скрыть";
        });
    }

    refreshJobs();
    window.setInterval(refreshJobs, 3000);
});
