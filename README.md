# 图床项目

这是一个前后端分离的校园图床：

- 前端：Vue 3 + Vite + Element Plus
- 后端：Spring Boot 3 + MySQL
- 核心要求：选择图片后，必须输入学号才能真正提交上传
- 展示页：单独提供一个大图墙页面，展示全部图片
- 上传凭证：每次上传成功后都会生成唯一活动凭证
- 后台：仅支持通过 `/admin` URL 访问，前台不显示入口，且需要密码

## 目录结构

```text
picture/
├── backend
└── frontend
```

## 后端启动

```bash
cd backend
./mvnw spring-boot:run
```

后端默认地址：`http://localhost:8080`

- 图片接口：`GET /api/images`
- 上传接口：`POST /api/images/upload`
- 图片访问：`/uploads/{filename}`
- 数据库名：`picture`
- 默认连接：`localhost:3306`
- 默认账号：`root`
- 默认密码：`ab321818`
- 后台默认密码：`admin123456`
- 可选公开地址前缀：`app.storage.public-base-url`

启动前先建库：

```sql
CREATE DATABASE picture DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
```

如果后端部署在服务器或域名下，可以在 [application.yml](/Users/ariven/1-jmiopenatom/picture/backend/src/main/resources/application.yml:1) 里配置：

```yml
app:
  admin:
    password: your-admin-password
  storage:
    public-base-url: https://your-domain.com
```

这样上传成功后返回的 `accessUrl` 会直接是公网地址。

## 前端启动

```bash
cd frontend
npm install
npm run dev
```

前端默认地址：`http://localhost:5173`

- 上传管理页：`/`
- 大图墙页：`/gallery`
- 后台管理页：手动访问 `/admin`，需要先输入密码

## 功能说明

1. 用户选择图片后，会弹出学号填写框。
2. 如果学号为空，则不能完成上传。
3. 上传成功后，系统会返回图片 URL 和唯一上传凭证，方便核验活动完成。
4. 上传凭证页面会提醒用户截图保存，便于后续活动核验。
5. 上传成功后，图片信息会写入数据库，文件保存到 `backend/uploads`。
6. 大图墙页面会拉取所有图片并按卡片墙展示。
7. 后台页面支持按学号、凭证、文件名、URL 搜索上传记录。
8. 后台相关接口需要密码，请求头使用 `X-Admin-Password`。
9. 后台支持单张删除、批量删除图片记录，并可将当前筛选结果下载为压缩包。
10. 为防止刷上传，同一 IP 或同一设备每天最多上传 5 张图片。
