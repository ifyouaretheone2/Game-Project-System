const authApiBase = "/api/auth";
const usersApiBase = "/api/users";
const projectsApiBase = "/api/projects";
const tasksApiBase = "/api/tasks";
const milestonesApiBase = "/api/milestones";

let authToken = localStorage.getItem("authToken");
let currentUser = null;
let projects = [];
let tasks = [];
let users = [];
let milestones = [];
let currentProjectId = null;

const loginPage = document.getElementById("loginPage");
const mainPage = document.getElementById("mainPage");
const loginForm = document.getElementById("loginForm");
const logoutBtn = document.getElementById("logoutBtn");
const userName = document.getElementById("userName");
const userRole = document.getElementById("userRole");
const projectCount = document.getElementById("projectCount");

const tabBtns = document.querySelectorAll(".tab-btn");
const tabPanels = document.querySelectorAll(".tab-panel");

const projectForm = document.getElementById("projectForm");
const resetProjectBtn = document.getElementById("resetProjectBtn");
const searchProjectInput = document.getElementById("searchProjectInput");
const projectGrid = document.getElementById("projectGrid");
const projectCardTemplate = document.getElementById("projectCardTemplate");

const taskForm = document.getElementById("taskForm");
const resetTaskBtn = document.getElementById("resetTaskBtn");
const filterProject = document.getElementById("filterProject");
const filterCategory = document.getElementById("filterCategory");
const filterStatus = document.getElementById("filterStatus");
const searchTaskInput = document.getElementById("searchTaskInput");
const taskList = document.getElementById("taskList");
const taskItemTemplate = document.getElementById("taskItemTemplate");

const kanbanProjectSelect = document.getElementById("kanbanProjectSelect");
const todoColumn = document.getElementById("todoColumn");
const inProgressColumn = document.getElementById("inProgressColumn");
const doneColumn = document.getElementById("doneColumn");
const todoCount = document.getElementById("todoCount");
const inProgressCount = document.getElementById("inProgressCount");
const doneCount = document.getElementById("doneCount");
const kanbanTaskTemplate = document.getElementById("kanbanTaskTemplate");

const progressProjectSelect = document.getElementById("progressProjectSelect");
const statTotal = document.getElementById("statTotal");
const statTodo = document.getElementById("statTodo");
const statInProgress = document.getElementById("statInProgress");
const statDone = document.getElementById("statDone");
const progressFill = document.getElementById("progressFill");
const progressText = document.getElementById("progressText");
const milestoneTimeline = document.getElementById("milestoneTimeline");
const milestoneItemTemplate = document.getElementById("milestoneItemTemplate");

const userForm = document.getElementById("userForm");
const resetUserBtn = document.getElementById("resetUserBtn");
const userList = document.getElementById("userList");
const userItemTemplate = document.getElementById("userItemTemplate");

async function apiRequest(url, options = {}) {
    const headers = {
        "Content-Type": "application/json",
        ...options.headers
    };
    if (authToken) {
        headers["Authorization"] = `Bearer ${authToken}`;
    }

    const response = await fetch(url, {
        ...options,
        headers
    });

    if (response.status === 401) {
        authToken = null;
        localStorage.removeItem("authToken");
        showLoginPage();
        throw new Error("未登录或会话已过期");
    }

    return response;
}

async function checkAuth() {
    if (!authToken) {
        showLoginPage();
        return;
    }

    try {
        const response = await apiRequest(`${authApiBase}/me`);
        if (response.ok) {
            currentUser = await response.json();
            showMainPage();
        } else {
            authToken = null;
            localStorage.removeItem("authToken");
            showLoginPage();
        }
    } catch (error) {
        showLoginPage();
    }
}

function showLoginPage() {
    loginPage.classList.remove("hidden");
    mainPage.classList.add("hidden");
}

function showMainPage() {
    loginPage.classList.add("hidden");
    mainPage.classList.remove("hidden");

    if (currentUser) {
        userName.textContent = currentUser.name;
        userRole.textContent = currentUser.roleName;
        
        if (currentUser.role === "ADMIN") {
            document.querySelectorAll(".admin-only").forEach(el => el.classList.remove("hidden"));
        } else {
            document.querySelectorAll(".admin-only").forEach(el => el.classList.add("hidden"));
        }
    }

    loadAllData();
}

async function login(event) {
    event.preventDefault();
    const username = document.getElementById("loginUsername").value.trim();
    const password = document.getElementById("loginPassword").value;

    try {
        const response = await fetch(`${authApiBase}/login`, {
            method: "POST",
            headers: { "Content-Type": "application/json" },
            body: JSON.stringify({ username, password })
        });

        if (response.ok) {
            const data = await response.json();
            authToken = data.token;
            currentUser = data.user;
            localStorage.setItem("authToken", authToken);
            showMainPage();
        } else {
            const error = await response.json();
            alert(error.message || "登录失败");
        }
    } catch (error) {
        alert("登录失败：" + error.message);
    }
}

async function logout() {
    try {
        await apiRequest(`${authApiBase}/logout`, { method: "POST" });
    } catch (error) {
    }
    authToken = null;
    currentUser = null;
    localStorage.removeItem("authToken");
    showLoginPage();
}

async function loadAllData() {
    await Promise.all([
        loadProjects(),
        loadTasks(),
        loadUsers()
    ]);
}

async function loadProjects() {
    try {
        const response = await apiRequest(projectsApiBase);
        if (response.ok) {
            projects = await response.json();
            projectCount.textContent = String(projects.length);
            renderProjects();
            updateProjectSelects();
        }
    } catch (error) {
        console.error("加载项目失败:", error);
    }
}

async function loadTasks() {
    try {
        const response = await apiRequest(tasksApiBase);
        if (response.ok) {
            tasks = await response.json();
            renderTasks();
        }
    } catch (error) {
        console.error("加载任务失败:", error);
    }
}

async function loadUsers() {
    try {
        const response = await apiRequest(usersApiBase);
        if (response.ok) {
            users = await response.json();
            renderUsers();
            updateUserSelects();
        }
    } catch (error) {
        console.error("加载用户失败:", error);
    }
}

async function loadMilestones(projectId) {
    try {
        const response = await apiRequest(`${projectsApiBase}/${projectId}/milestones`);
        if (response.ok) {
            milestones = await response.json();
            renderMilestones();
        }
    } catch (error) {
        console.error("加载里程碑失败:", error);
    }
}

function renderProjects() {
    const keyword = searchProjectInput.value.trim().toLowerCase();
    const filtered = projects.filter((project) => {
        const text = [project.name, project.platform, project.status, project.type]
            .join(" ")
            .toLowerCase();
        return text.includes(keyword);
    });

    projectGrid.innerHTML = "";

    if (!filtered.length) {
        projectGrid.innerHTML = '<div class="empty-state">没有匹配的项目，试试新增一个游戏项目。</div>';
        return;
    }

    filtered.forEach((project) => {
        const fragment = projectCardTemplate.content.cloneNode(true);
        fragment.querySelector(".project-name").textContent = project.name;
        fragment.querySelector(".project-type").textContent = project.type;
        fragment.querySelector(".status-badge").textContent = project.status;
        fragment.querySelector(".project-platform").textContent = project.platform;
        fragment.querySelector(".project-date").textContent = project.releaseDate;
        fragment.querySelector(".project-description").textContent = project.description;

        fragment.querySelector(".edit-btn").addEventListener("click", () => fillProjectForm(project));
        fragment.querySelector(".view-tasks-btn").addEventListener("click", () => viewProjectTasks(project));
        fragment.querySelector(".delete-btn").addEventListener("click", () => deleteProject(project.id));

        projectGrid.appendChild(fragment);
    });
}

function fillProjectForm(project) {
    document.getElementById("projectId").value = project.id;
    document.getElementById("name").value = project.name;
    document.getElementById("type").value = project.type;
    document.getElementById("status").value = project.status;
    document.getElementById("platform").value = project.platform;
    document.getElementById("releaseDate").value = project.releaseDate;
    document.getElementById("description").value = project.description;
}

function viewProjectTasks(project) {
    document.querySelector('[data-tab="tasks"]').click();
    filterProject.value = project.id;
    renderTasks();
}

function resetProjectForm() {
    projectForm.reset();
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
    const url = projectId ? `${projectsApiBase}/${projectId}` : projectsApiBase;

    try {
        const response = await apiRequest(url, {
            method,
            body: JSON.stringify(payload)
        });

        if (!response.ok) {
            const error = await response.json();
            alert(error.message || "保存失败");
            return;
        }

        resetProjectForm();
        await loadProjects();
    } catch (error) {
        alert("保存失败：" + error.message);
    }
}

async function deleteProject(id) {
    const confirmed = window.confirm("确认删除这个项目吗？相关任务和里程碑也会被删除。");
    if (!confirmed) {
        return;
    }

    try {
        const response = await apiRequest(`${projectsApiBase}/${id}`, { method: "DELETE" });
        if (!response.ok) {
            const error = await response.json();
            alert(error.message || "删除失败");
            return;
        }

        await loadProjects();
        await loadTasks();
    } catch (error) {
        alert("删除失败：" + error.message);
    }
}

function updateProjectSelects() {
    const selects = [
        document.getElementById("taskProjectId"),
        document.getElementById("filterProject"),
        document.getElementById("kanbanProjectSelect"),
        document.getElementById("progressProjectSelect")
    ];

    selects.forEach(select => {
        const currentValue = select.value;
        select.innerHTML = "";
        
        const defaultOption = document.createElement("option");
        if (select.id === "taskProjectId") {
            defaultOption.value = "";
            defaultOption.textContent = "请选择项目";
        } else if (select.id === "filterProject") {
            defaultOption.value = "";
            defaultOption.textContent = "所有项目";
        } else {
            defaultOption.value = "";
            defaultOption.textContent = "请选择项目";
        }
        select.appendChild(defaultOption);

        projects.forEach(project => {
            const option = document.createElement("option");
            option.value = project.id;
            option.textContent = project.name;
            select.appendChild(option);
        });

        if (currentValue && projects.some(p => String(p.id) === currentValue)) {
            select.value = currentValue;
        }
    });
}

function renderTasks() {
    const projectFilter = filterProject.value;
    const categoryFilter = filterCategory.value;
    const statusFilter = filterStatus.value;
    const keyword = searchTaskInput.value.trim().toLowerCase();

    const filtered = tasks.filter((task) => {
        if (projectFilter && task.projectId !== parseInt(projectFilter)) return false;
        if (categoryFilter && task.category !== categoryFilter) return false;
        if (statusFilter && task.status !== statusFilter) return false;
        if (keyword && !task.title.toLowerCase().includes(keyword)) return false;
        return true;
    });

    taskList.innerHTML = "";

    if (!filtered.length) {
        taskList.innerHTML = '<div class="empty-state">没有匹配的任务。</div>';
        return;
    }

    filtered.forEach((task) => {
        const fragment = taskItemTemplate.content.cloneNode(true);
        fragment.querySelector(".task-title").textContent = task.title;
        fragment.querySelector(".task-category").textContent = task.categoryName;
        fragment.querySelector(".task-priority").textContent = task.priorityName;
        fragment.querySelector(".task-priority").className = `task-priority priority-${task.priority.toLowerCase()}`;
        fragment.querySelector(".task-status-badge").textContent = task.statusName;
        fragment.querySelector(".task-status-badge").className = `task-status-badge status-${task.status.toLowerCase()}`;
        
        const project = projects.find(p => p.id === task.projectId);
        fragment.querySelector(".task-project").textContent = project ? `项目：${project.name}` : "项目：未知";
        fragment.querySelector(".task-assignee").textContent = task.assigneeName ? `负责人：${task.assigneeName}` : "负责人：未分配";
        fragment.querySelector(".task-deadline").textContent = task.deadline ? `截止：${task.deadline}` : "";
        fragment.querySelector(".task-desc").textContent = task.description || "暂无描述";

        fragment.querySelector(".edit-task-btn").addEventListener("click", () => fillTaskForm(task));
        fragment.querySelector(".delete-task-btn").addEventListener("click", () => deleteTask(task.id));

        taskList.appendChild(fragment);
    });
}

function fillTaskForm(task) {
    document.getElementById("taskId").value = task.id;
    document.getElementById("taskProjectId").value = task.projectId;
    document.getElementById("taskTitle").value = task.title;
    document.getElementById("taskCategory").value = task.category;
    document.getElementById("taskAssignee").value = task.assigneeId || "";
    document.getElementById("taskDeadline").value = task.deadline || "";
    document.getElementById("taskPriority").value = task.priority;
    document.getElementById("taskStatus").value = task.status;
    document.getElementById("taskDescription").value = task.description || "";
}

function resetTaskForm() {
    taskForm.reset();
    document.getElementById("taskId").value = "";
}

async function saveTask(event) {
    event.preventDefault();

    const assigneeId = document.getElementById("taskAssignee").value;
    const payload = {
        projectId: parseInt(document.getElementById("taskProjectId").value),
        title: document.getElementById("taskTitle").value.trim(),
        category: document.getElementById("taskCategory").value,
        assigneeId: assigneeId ? parseInt(assigneeId) : null,
        deadline: document.getElementById("taskDeadline").value,
        priority: document.getElementById("taskPriority").value,
        status: document.getElementById("taskStatus").value,
        description: document.getElementById("taskDescription").value.trim()
    };

    const taskId = document.getElementById("taskId").value;
    const method = taskId ? "PUT" : "POST";
    const url = taskId ? `${tasksApiBase}/${taskId}` : tasksApiBase;

    try {
        const response = await apiRequest(url, {
            method,
            body: JSON.stringify(payload)
        });

        if (!response.ok) {
            const error = await response.json();
            alert(error.message || "保存失败");
            return;
        }

        resetTaskForm();
        await loadTasks();
        if (currentProjectId) {
            loadKanban(currentProjectId);
            loadProgress(currentProjectId);
        }
    } catch (error) {
        alert("保存失败：" + error.message);
    }
}

async function deleteTask(id) {
    const confirmed = window.confirm("确认删除这个任务吗？");
    if (!confirmed) {
        return;
    }

    try {
        const response = await apiRequest(`${tasksApiBase}/${id}`, { method: "DELETE" });
        if (!response.ok) {
            const error = await response.json();
            alert(error.message || "删除失败");
            return;
        }

        await loadTasks();
        if (currentProjectId) {
            loadKanban(currentProjectId);
            loadProgress(currentProjectId);
        }
    } catch (error) {
        alert("删除失败：" + error.message);
    }
}

function updateUserSelects() {
    const selects = [
        document.getElementById("taskAssignee")
    ];

    selects.forEach(select => {
        const currentValue = select.value;
        const defaultOption = select.querySelector("option[value='']");
        select.innerHTML = "";
        
        if (defaultOption) {
            select.appendChild(defaultOption);
        } else {
            const option = document.createElement("option");
            option.value = "";
            option.textContent = "未分配";
            select.appendChild(option);
        }

        users.forEach(user => {
            const option = document.createElement("option");
            option.value = user.id;
            option.textContent = user.name;
            select.appendChild(option);
        });

        if (currentValue) {
            select.value = currentValue;
        }
    });
}

async function loadKanban(projectId) {
    if (!projectId) {
        todoColumn.innerHTML = "";
        inProgressColumn.innerHTML = "";
        doneColumn.innerHTML = "";
        todoCount.textContent = "0";
        inProgressCount.textContent = "0";
        doneCount.textContent = "0";
        return;
    }

    currentProjectId = projectId;

    try {
        const response = await apiRequest(`${projectsApiBase}/${projectId}/kanban`);
        if (response.ok) {
            const kanban = await response.json();
            
            renderKanbanColumn(todoColumn, kanban.TODO || [], "todo");
            renderKanbanColumn(inProgressColumn, kanban.IN_PROGRESS || [], "in-progress");
            renderKanbanColumn(doneColumn, kanban.DONE || [], "done");

            todoCount.textContent = (kanban.TODO || []).length;
            inProgressCount.textContent = (kanban.IN_PROGRESS || []).length;
            doneCount.textContent = (kanban.DONE || []).length;
        }
    } catch (error) {
        console.error("加载看板失败:", error);
    }
}

function renderKanbanColumn(column, taskList, statusClass) {
    column.innerHTML = "";
    taskList.forEach(task => {
        const fragment = kanbanTaskTemplate.content.cloneNode(true);
        const taskElement = fragment.querySelector(".kanban-task");
        taskElement.dataset.taskId = task.id;
        taskElement.dataset.currentStatus = task.status;
        
        fragment.querySelector(".kanban-task-title").textContent = task.title;
        fragment.querySelector(".kanban-task-priority").textContent = task.priorityName;
        fragment.querySelector(".kanban-task-priority").className = `kanban-task-priority priority-${task.priority.toLowerCase()}`;
        fragment.querySelector(".kanban-task-assignee").textContent = task.assigneeName || "未分配";
        fragment.querySelector(".kanban-task-deadline").textContent = task.deadline || "";

        taskElement.addEventListener("dragstart", handleDragStart);
        column.appendChild(fragment);
    });
}

let draggedTask = null;

function handleDragStart(e) {
    draggedTask = {
        id: e.target.dataset.taskId,
        status: e.target.dataset.currentStatus
    };
    e.target.classList.add("dragging");
}

document.querySelectorAll(".kanban-column").forEach(column => {
    column.addEventListener("dragover", (e) => {
        e.preventDefault();
        column.classList.add("drag-over");
    });

    column.addEventListener("dragleave", (e) => {
        column.classList.remove("drag-over");
    });

    column.addEventListener("drop", async (e) => {
        e.preventDefault();
        column.classList.remove("drag-over");
        
        if (!draggedTask) return;

        const newStatus = column.dataset.status;
        if (newStatus === draggedTask.status) return;

        const task = tasks.find(t => t.id === parseInt(draggedTask.id));
        if (task) {
            const payload = {
                ...task,
                status: newStatus
            };

            try {
                const response = await apiRequest(`${tasksApiBase}/${task.id}`, {
                    method: "PUT",
                    body: JSON.stringify(payload)
                });

                if (response.ok) {
                    await loadTasks();
                    loadKanban(currentProjectId);
                    loadProgress(currentProjectId);
                }
            } catch (error) {
                console.error("更新任务状态失败:", error);
            }
        }

        draggedTask = null;
        document.querySelectorAll(".dragging").forEach(el => el.classList.remove("dragging"));
    });
});

async function loadProgress(projectId) {
    if (!projectId) {
        statTotal.textContent = "0";
        statTodo.textContent = "0";
        statInProgress.textContent = "0";
        statDone.textContent = "0";
        progressFill.style.width = "0%";
        progressText.textContent = "完成率: 0%";
        milestoneTimeline.innerHTML = '<div class="empty-state">请选择一个项目</div>';
        return;
    }

    currentProjectId = projectId;

    try {
        const response = await apiRequest(`${projectsApiBase}/${projectId}/burndown`);
        if (response.ok) {
            const data = await response.json();
            statTotal.textContent = data.totalTasks;
            statTodo.textContent = data.todoTasks;
            statInProgress.textContent = data.inProgressTasks;
            statDone.textContent = data.completedTasks;
            
            const rate = parseFloat(data.completionRate) * 100;
            progressFill.style.width = `${rate}%`;
            progressText.textContent = `完成率: ${rate.toFixed(0)}%`;
        }

        await loadMilestones(projectId);
    } catch (error) {
        console.error("加载进度失败:", error);
    }
}

function renderMilestones() {
    milestoneTimeline.innerHTML = "";

    if (!milestones.length) {
        milestoneTimeline.innerHTML = '<div class="empty-state">暂无里程碑</div>';
        return;
    }

    milestones.forEach(milestone => {
        const fragment = milestoneItemTemplate.content.cloneNode(true);
        fragment.querySelector(".milestone-name").textContent = milestone.name;
        fragment.querySelector(".milestone-date").textContent = milestone.date;
        fragment.querySelector(".milestone-desc").textContent = milestone.description || "暂无描述";
        fragment.querySelector(".milestone-status").textContent = milestone.completed ? "已完成" : "进行中";
        fragment.querySelector(".milestone-status").className = `milestone-status ${milestone.completed ? "completed" : "pending"}`;
        
        const dot = fragment.querySelector(".timeline-dot");
        dot.classList.add(milestone.completed ? "completed" : "pending");

        milestoneTimeline.appendChild(fragment);
    });
}

function renderUsers() {
    userList.innerHTML = "";

    if (!users.length) {
        userList.innerHTML = '<div class="empty-state">暂无用户</div>';
        return;
    }

    users.forEach(user => {
        const fragment = userItemTemplate.content.cloneNode(true);
        fragment.querySelector(".user-name").textContent = user.name;
        fragment.querySelector(".user-role").textContent = user.roleName;
        fragment.querySelector(".user-username").textContent = `账号：${user.username}`;
        fragment.querySelector(".user-email").textContent = user.email || "";

        fragment.querySelector(".edit-user-btn").addEventListener("click", () => fillUserForm(user));
        fragment.querySelector(".delete-user-btn").addEventListener("click", () => deleteUser(user.id));

        userList.appendChild(fragment);
    });
}

function fillUserForm(user) {
    document.getElementById("userId").value = user.id;
    document.getElementById("userUsername").value = user.username;
    document.getElementById("userPassword").value = "";
    document.getElementById("userNameInput").value = user.name;
    document.getElementById("userRoleSelect").value = user.role;
    document.getElementById("userEmail").value = user.email || "";
}

function resetUserForm() {
    userForm.reset();
    document.getElementById("userId").value = "";
}

async function saveUser(event) {
    event.preventDefault();

    const userId = document.getElementById("userId").value;
    const password = document.getElementById("userPassword").value;

    const payload = {
        username: document.getElementById("userUsername").value.trim(),
        name: document.getElementById("userNameInput").value.trim(),
        role: document.getElementById("userRoleSelect").value,
        email: document.getElementById("userEmail").value.trim()
    };

    if (password) {
        payload.password = password;
    }

    const method = userId ? "PUT" : "POST";
    const url = userId ? `${usersApiBase}/${userId}` : usersApiBase;

    try {
        const response = await apiRequest(url, {
            method,
            body: JSON.stringify(payload)
        });

        if (!response.ok) {
            const error = await response.json();
            alert(error.message || "保存失败");
            return;
        }

        resetUserForm();
        await loadUsers();
    } catch (error) {
        alert("保存失败：" + error.message);
    }
}

async function deleteUser(id) {
    const confirmed = window.confirm("确认删除这个用户吗？");
    if (!confirmed) {
        return;
    }

    try {
        const response = await apiRequest(`${usersApiBase}/${id}`, { method: "DELETE" });
        if (!response.ok) {
            const error = await response.json();
            alert(error.message || "删除失败");
            return;
        }

        await loadUsers();
    } catch (error) {
        alert("删除失败：" + error.message);
    }
}

tabBtns.forEach(btn => {
    btn.addEventListener("click", () => {
        const tab = btn.dataset.tab;
        
        tabBtns.forEach(b => b.classList.remove("active"));
        btn.classList.add("active");

        tabPanels.forEach(panel => {
            panel.classList.remove("active");
            if (panel.id === `${tab}Tab`) {
                panel.classList.add("active");
            }
        });

        if (tab === "kanban" && currentProjectId) {
            loadKanban(currentProjectId);
        }
        if (tab === "progress" && currentProjectId) {
            loadProgress(currentProjectId);
        }
    });
});

loginForm.addEventListener("submit", login);
logoutBtn.addEventListener("click", logout);

projectForm.addEventListener("submit", saveProject);
resetProjectBtn.addEventListener("click", resetProjectForm);
searchProjectInput.addEventListener("input", renderProjects);

taskForm.addEventListener("submit", saveTask);
resetTaskBtn.addEventListener("click", resetTaskForm);
filterProject.addEventListener("change", renderTasks);
filterCategory.addEventListener("change", renderTasks);
filterStatus.addEventListener("change", renderTasks);
searchTaskInput.addEventListener("input", renderTasks);

kanbanProjectSelect.addEventListener("change", (e) => {
    loadKanban(e.target.value ? parseInt(e.target.value) : null);
});

progressProjectSelect.addEventListener("change", (e) => {
    loadProgress(e.target.value ? parseInt(e.target.value) : null);
});

userForm.addEventListener("submit", saveUser);
resetUserBtn.addEventListener("click", resetUserForm);

checkAuth();
