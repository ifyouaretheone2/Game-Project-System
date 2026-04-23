# 游戏项目管理系统

一个使用 `HTML + Java` 实现的轻量级游戏项目管理系统，适合做课程作业、练手项目或小团队内部演示。

## 功能

- 游戏项目列表展示
- 按名称、平台、状态搜索
- 新增项目
- 编辑项目
- 删除项目
- 首页统计当前项目数量

## 技术栈

- 前端：原生 `HTML + CSS + JavaScript`
- 后端：原生 `Java HttpServer`
- 构建：`Maven`

## 运行方式

确保本机已安装：

- `JDK 17+`
- `Maven 3.9+`

在项目根目录执行：

```bash
mvn compile exec:java
```

启动后打开：

[http://localhost:8080](http://localhost:8080)

## 项目结构

```text
src
├─ main
│  ├─ java/com/example/GameProjectManagementServer.java
│  └─ resources/static
│     ├─ index.html
│     ├─ style.css
│     └─ app.js
└─ ...
```

## 说明

当前版本使用内存存储数据，重启服务后示例数据会重新加载。如果你需要，我也可以继续帮你升级成：

- 连接 MySQL 的数据库版本
- 带登录功能的版本
- 使用 Spring Boot 的版本
