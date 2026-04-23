const apiBase = "/api/projects";

const form = document.getElementById("projectForm");
const resetBtn = document.getElementById("resetBtn");
const searchInput = document.getElementById("searchInput");
const projectGrid = document.getElementById("projectGrid");
const projectCount = document.getElementById("projectCount");
const template = document.getElementById("projectCardTemplate");

let projects = [];

async function fetchProjects() {
    const response = await fetch(apiBase);
    projects = await response.json();
    renderProjects();
}

function renderProjects() {
    const keyword = searchInput.value.trim().toLowerCase();
    const filtered = projects.filter((project) => {
        const text = [project.name, project.platform, project.status, project.type]
            .join(" ")
            .toLowerCase();
        return text.includes(keyword);
    });

    projectGrid.innerHTML = "";
    projectCount.textContent = String(filtered.length);

    if (!filtered.length) {
        projectGrid.innerHTML = '<div class="empty-state">没有匹配的项目，试试新增一个游戏项目。</div>';
        return;
    }

    filtered.forEach((project) => {
        const fragment = template.content.cloneNode(true);
        fragment.querySelector(".project-name").textContent = project.name;
        fragment.querySelector(".project-type").textContent = project.type;
        fragment.querySelector(".status-badge").textContent = project.status;
        fragment.querySelector(".project-platform").textContent = project.platform;
        fragment.querySelector(".project-date").textContent = project.releaseDate;
        fragment.querySelector(".project-description").textContent = project.description;

        fragment.querySelector(".edit-btn").addEventListener("click", () => fillForm(project));
        fragment.querySelector(".delete-btn").addEventListener("click", () => removeProject(project.id));

        projectGrid.appendChild(fragment);
    });
}

function fillForm(project) {
    document.getElementById("projectId").value = project.id;
    document.getElementById("name").value = project.name;
    document.getElementById("type").value = project.type;
    document.getElementById("status").value = project.status;
    document.getElementById("platform").value = project.platform;
    document.getElementById("releaseDate").value = project.releaseDate;
    document.getElementById("description").value = project.description;
}

function resetForm() {
    form.reset();
    document.getElementById("projectId").value = "";
}

async function saveProject(event) {
    event.preventDefault();

    const payload = {
        name: document.getElementById("name").value.trim(),
        type: document.getElementById("type").value,
        status: document.getElementById("status").value,
        platform: document.getElementById("platform").value.trim(),
        releaseDate: document.getElementById("releaseDate").value,
        description: document.getElementById("description").value.trim()
    };

    const projectId = document.getElementById("projectId").value;
    const method = projectId ? "PUT" : "POST";
    const url = projectId ? `${apiBase}/${projectId}` : apiBase;

    const response = await fetch(url, {
        method,
        headers: {
            "Content-Type": "application/json"
        },
        body: JSON.stringify(payload)
    });

    if (!response.ok) {
        const error = await response.json();
        alert(error.message || "保存失败");
        return;
    }

    resetForm();
    await fetchProjects();
}

async function removeProject(id) {
    const confirmed = window.confirm("确认删除这个项目吗？");
    if (!confirmed) {
        return;
    }

    const response = await fetch(`${apiBase}/${id}`, { method: "DELETE" });
    if (!response.ok) {
        alert("删除失败");
        return;
    }

    await fetchProjects();
}

form.addEventListener("submit", saveProject);
resetBtn.addEventListener("click", resetForm);
searchInput.addEventListener("input", renderProjects);

fetchProjects();
