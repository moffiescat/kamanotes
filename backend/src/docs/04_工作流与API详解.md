# 工作流与 API 详解

## 1. 核心业务流程

### 1.1 用户注册登录流程

```
用户注册
  POST /api/users
  → UserService.createUser()
  → 密码 BCrypt 加密存储
  → 返回用户信息

用户登录
  POST /api/users/login
  → UserService.login(account, password)
  → BCrypt 密码验证
  → JwtUtil.generateToken(userId) 生成 JWT
  → 返回 Token + 用户信息

自动登录
  POST /api/users/whoami
  → TokenInterceptor 解析 Token
  → 获取 userId
  → 返回当前用户信息
```

### 1.2 笔记发布流程

```
用户发布笔记
  POST /api/notes
  → @NeedLogin 验证登录状态
  → CreateNoteRequest { questionId?, content }
  → NoteService.createNote(userId, request)
  → NoteMapper.insert()
  → 返回笔记信息

笔记互动
  点赞: POST /api/like/note/{noteId}
  评论: POST /api/comments { noteId, content }
  收藏: POST /api/collections/{collectionId}/notes
```

### 1.3 题目练习流程

```
用户获取题目列表
  GET /api/questions
  → QuestionService.getQuestions(queryParams)
  → 返回分页题目列表

获取训练营题目
  GET /api/questionlist-items?questionListId=x
  → QuestionListItemService.getByQuestionListId()
  → 返回题目列表（含 sortOrder）

搜索题目
  POST /api/questions/search
  → SearchService.searchQuestions(keyword)
  → 返回匹配题目
```

### 1.4 管理端题目管理流程

```
创建题目
  POST /api/admin/questions
  → QuestionService.createQuestion(body)
  → QuestionMapper.insert()
  → 返回创建结果

批量创建题目
  POST /api/admin/questions/batch
  → QuestionService.createQuestionsBatch(questions)
  → 批量插入数据库

管理题单
  POST /api/admin/questionlists
  → QuestionListService.create(body)

添加题目到题单
  POST /api/admin/questionlist-items
  → QuestionListItemService.addQuestion(questionListId, questionId, sortOrder)
```

---

## 2. 认证与授权

### 2.1 Token 处理流程

```
请求进入
  ↓
TraceIdFilter (生成 TraceId)
  ↓
TokenInterceptor
  ├─ 排除路径: /api/users (登录注册)
  ├─ 提取 Header: Authorization: Bearer <token>
  ├─ JwtUtil.parseToken(token) → userId
  └─ RequestScopeData.setUserId(userId)
  ↓
Controller / Service
  ↓
响应
```

### 2.2 权限检查

**@NeedLogin 注解：**
- 标注在需要登录的方法上
- `NeedLoginAspect` 切面检查 `RequestScopeData.userId`
- 未登录返回 401

**管理员检查：**
- `User.isAdmin` 字段判断
- 管理端 API 通过路径前缀 `/api/admin/` 区分

---

## 3. 数据查询流程

### 3.1 分页查询

```
请求: GET /api/notes?page=1&pageSize=10

→ NoteController.getNotes(noteQueryParams)
  └─ NoteService.getNotes(queryParams)
      └─ NoteMapper.selectByParams(params)
          ├─ LIMIT offset, pageSize
          └─ COUNT total

响应: PaginationApiResponse<NoteVO>
```

### 3.2 搜索流程

```
请求: GET /api/search/notes?keyword=Java

→ SearchController.searchNotes(keyword)
  └─ SearchService.searchNotes(keyword)
      └─ MySQL LIKE 查询

请求: POST /api/questions/search (JSON body)
  └─ QuestionService.searchByBody(body)
```

---

## 4. 消息通知流程

### 4.1 消息类型

| MessageType | 说明 |
|-------------|------|
| SYSTEM | 系统消息 |
| COMMENT | 评论通知 |
| LIKE | 点赞通知 |
| FOLLOW | 关注通知 |

### 4.2 消息发送

```
用户评论笔记
  → CommentService.createComment()
  → MessageEvent.publish COMMENT 类型事件
  → MessageService.saveMessage()
  → 笔记作者收到消息

用户点赞笔记
  → NoteLikeService.like()
  → MessageService.saveMessage()
```

### 4.3 消息查询

```
GET /api/messages
  → MessageService.getMessages(userId, params)
  → 返回分页消息列表

GET /api/messages/unread/count
  → MessageService.getUnreadCount(userId)
```

---

## 5. 文件上传流程

```
POST /api/upload/image
  → UploadController.uploadImage(file)
  → UploadService.uploadImage(file)
  → LocalFileService.saveFile(file)
  → 保存到: ${upload.path}/images/{timestamp}_{filename}
  → 返回访问 URL: /images/{filename}

访问上传的文件
  GET /images/{filename}
  → WebConfig 静态资源映射
  → 返回文件内容
```

---

## 6. 缓存策略 (Redis)

### 6.1 主要使用场景

| 场景 | Key 模式 | TTL |
|------|----------|-----|
| 邮箱验证码 | `email:verify:{email}` | 15 分钟 |
| 发送频率限制 | `email:rate:{email}` | 60 秒 |
| 用户会话 | `user:session:{userId}` | 可配置 |

### 6.2 验证码流程

```
请求验证码
  GET /api/email/verify-code?email=xxx
  → 检查发送频率 Redis
  → 生成 6 位验证码
  → 存储到 Redis (15分钟)
  → 发送邮件
```

---

## 7. API 完整列表

### 用户相关

| 方法 | 路径 | 说明 |
|------|------|------|
| POST | /api/users | 注册 |
| POST | /api/users/login | 登录 |
| POST | /api/users/whoami | 自动登录 |
| GET | /api/users/{userId} | 获取用户信息 |
| PATCH | /api/users/me | 更新个人信息 |
| POST | /api/users/avatar | 上传头像 |

### 笔记相关

| 方法 | 路径 | 说明 |
|------|------|------|
| GET | /api/notes | 笔记列表 |
| POST | /api/notes | 创建笔记 |
| PATCH | /api/notes/{noteId} | 更新笔记 |
| DELETE | /api/notes/{noteId} | 删除笔记 |
| GET | /api/notes/ranklist | 排行榜 |
| GET | /api/notes/heatmap | 热力图 |

### 题目相关

| 方法 | 路径 | 说明 |
|------|------|------|
| GET | /api/questions | 题目列表 |
| POST | /api/questions/search | 搜索题目 |
| GET | /api/questions/{questionId} | 题目详情 |

### 管理端题目

| 方法 | 路径 | 说明 |
|------|------|------|
| GET | /api/admin/questions | 所有题目 |
| POST | /api/admin/questions | 创建题目 |
| POST | /api/admin/questions/batch | 批量创建 |
| PATCH | /api/admin/questions/{id} | 更新题目 |
| DELETE | /api/admin/questions/{id} | 删除题目 |

### 题单相关

| 方法 | 路径 | 说明 |
|------|------|------|
| GET | /api/questionlist-items | 训练营题目 |
| GET | /api/admin/questionlists | 所有题单 |
| POST | /api/admin/questionlists | 创建题单 |
| PATCH | /api/admin/questionlists/{id} | 更新题单 |
| DELETE | /api/admin/questionlists/{id} | 删除题单 |
| POST | /api/admin/questionlist-items | 添加题目 |
| DELETE | /api/admin/questionlist-items/{qlId}/{qId} | 移除题目 |
| PATCH | /api/admin/questionlist-items/sort | 排序 |

### 分类相关

| 方法 | 路径 | 说明 |
|------|------|------|
| GET | /api/categories | 用户获取分类 |
| GET | /api/admin/categories | 管理端获取分类 |
| POST | /api/admin/categories | 创建分类 |
| PATCH | /api/admin/categories/{id} | 更新分类 |
| DELETE | /api/admin/categories/{id} | 删除分类 |

### 收藏相关

| 方法 | 路径 | 说明 |
|------|------|------|
| GET | /api/collections | 收藏夹列表 |
| POST | /api/collections | 创建收藏夹 |
| DELETE | /api/collections/{id} | 删除收藏夹 |
| POST | /api/collections/batch | 批量操作 |

### 评论相关

| 方法 | 路径 | 说明 |
|------|------|------|
| GET | /api/comments | 评论列表 |
| POST | /api/comments | 创建评论 |
| PATCH | /api/comments/{id} | 更新评论 |
| DELETE | /api/comments/{id} | 删除评论 |
| POST | /api/comments/{id}/like | 点赞 |
| DELETE | /api/comments/{id}/like | 取消点赞 |

### 消息相关

| 方法 | 路径 | 说明 |
|------|------|------|
| GET | /api/messages | 消息列表 |
| PATCH | /api/messages/{id}/read | 标记已读 |
| PATCH | /api/messages/all/read | 全部已读 |
| PATCH | /api/messages/batch/read | 批量已读 |
| DELETE | /api/messages/{id} | 删除消息 |
| GET | /api/messages/unread/count | 未读数量 |

### 其他

| 方法 | 路径 | 说明 |
|------|------|------|
| POST | /api/like/note/{noteId} | 点赞笔记 |
| DELETE | /api/like/note/{noteId} | 取消点赞 |
| GET | /api/search/notes | 搜索笔记 |
| GET | /api/search/users | 搜索用户 |
| GET | /api/search/notes/tag | 按标签搜索 |
| GET | /api/statistic | 数据统计 |
| GET | /api/email/verify-code | 发送验证码 |
| POST | /api/upload/image | 上传图片 |

---

## 8. 统一响应格式

### 成功响应

```json
{
  "code": 200,
  "message": "success",
  "data": { ... }
}
```

### 分页响应

```json
{
  "code": 200,
  "message": "success",
  "data": {
    "list": [...],
    "total": 100,
    "page": 1,
    "pageSize": 10
  }
}
```

### 错误响应

```json
{
  "code": 401,
  "message": "Please login first",
  "data": null
}
```

### 错误码

| Code | 说明 |
|------|------|
| 200 | 成功 |
| 400 | 参数错误 |
| 401 | 未登录 |
| 403 | 无权限 |
| 404 | 资源不存在 |
| 500 | 服务器错误 |