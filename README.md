# Artwork Gallery JWT Security

Module này cài đặt xác thực stateless JWT (Access Token & Refresh Token) cho hệ thống quản lý phòng tranh. Bao gồm token management, role-based access control, và data filtering dựa trên quyền người dùng.

## 🔐 Test Credentials

Dữ liệu mẫu được khởi tạo tự động:

| Username | Password | Role |
|----------|----------|------|
| `admin` | `admin123` | `ROLE_ADMIN` |
| `artist1` | `artist123` | `ROLE_ARTIST` |
| `artist2` | `artist123` | `ROLE_ARTIST` |

## 🏗️ Architecture

- **Authentication**: JWT-based (Stateless)
- **Session Management**: Token sessions tracked in database
- **Authorization**: Role-based access control (RBAC)
- **Data Filtering**: Stream API with role-based visibility rules

## ⚙️ Configuration

### JWT Settings
- **Access Token**: 15 minutes (900,000 ms)
- **Refresh Token**: 7 days (604,800,000 ms)
- **Algorithm**: HMAC-SHA256
- **Secret Key**: Base64-encoded (32+ characters required)

### Database
- **Type**: MySQL
- **URL**: `jdbc:mysql://localhost:3306/artwork_gallery`
- **Auto DDL**: update mode

### Entities
- `Account`: User account with multiple roles
- `Role`: Role definitions (ROLE_ADMIN, ROLE_ARTIST)
- `TokenSession`: JWT session tracking (revoke/expire status)
- `Artwork`: Art pieces with visibility control

## 🔗 API Endpoints

### Authentication

#### 1. POST `/api/gallery/auth/login`

Đăng nhập và nhận Access Token + Refresh Token.

**Request:**
```json
{
  "username": "admin",
  "password": "admin123"
}
```

**Response (200 OK):**
```json
{
  "accessToken": "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9...",
  "refreshToken": "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9..."
}
```

**Errors:**
| Code | Error | Description |
|------|-------|-------------|
| 401 | Unauthorized | Invalid username or password |
| 400 | Bad Request | Missing username or password |

**Notes:**
- Access Token có thể dùng trong 15 phút
- Refresh Token lưu trong database và có thể dùng trong 7 ngày
- Refresh Token có thể bị revoke nếu user logout

---

#### 2. POST `/api/gallery/auth/refresh`

Lấy Access Token mới từ Refresh Token có hiệu lực.

**Request:**
```json
{
  "refreshToken": "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9..."
}
```

**Response (200 OK):**
```json
{
  "accessToken": "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9...",
  "refreshToken": "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9..."
}
```

**Errors:**
| Code | Error | Description |
|------|-------|-------------|
| 401 | Unauthorized | Refresh token invalid, revoked, or expired |
| 400 | Bad Request | Missing refreshToken |

**Notes:**
- Dùng Stream API để kiểm tra trạng thái session trong DB
- Nếu refresh token đã revoke hoặc expire, trả về 401

---

#### 3. POST `/api/gallery/auth/logout`

Đăng xuất và revoke tất cả session hiện tại của user.

**Headers:**
```
Authorization: Bearer {accessToken}
```

**Response (200 OK):**
```json
{
  "message": "Logged out successfully"
}
```

**Errors:**
| Code | Error | Description |
|------|-------|-------------|
| 401 | Unauthorized | No valid token or token expired |

**Notes:**
- Sử dụng Stream API để duyệt qua các session và set `is_revoked = true`
- SecurityContext được xóa sau logout
- Tất cả tokens của user sẽ không còn hiệu lực

---

### Data Access

#### 4. GET `/api/gallery/artworks`

Lấy danh sách artwork dựa trên quyền người dùng.

**Headers:**
```
Authorization: Bearer {accessToken}
```

**Response (200 OK):**
```json
[
  {
    "id": 1,
    "title": "Public Landscape",
    "description": "Published artwork owned by artist1",
    "published": true,
    "ownerId": 2,
    "ownerUsername": "artist1"
  },
  {
    "id": 2,
    "title": "Private Sketch",
    "description": "Unpublished artwork owned by artist1",
    "published": false,
    "ownerId": 2,
    "ownerUsername": "artist1"
  }
]
```

**Errors:**
| Code | Error | Description |
|------|-------|-------------|
| 401 | Unauthorized | No token, invalid token, or token expired/revoked |

**Permission Rules:**

| Role | Can See |
|------|---------|
| `ROLE_ADMIN` | ✅ Tất cả artwork (published + unpublished) |
| `ROLE_ARTIST` | ✅ Public artwork (published=true) + Own unpublished artwork |
| No Role | ❌ 401 Unauthorized |

**Notes:**
- Sử dụng SecurityContextHolder để lấy user hiện tại
- Stream API (.filter()) loại bỏ các artwork không hợp lệ
- So sánh `artwork.owner_id` với current user ID

---

## 🔄 JWT Token Lifecycle

```
┌─────────────────────────────────────────────────────┐
│ 1. LOGIN                                             │
│    - Verify username/password                        │
│    - Create TokenSession in DB                       │
│    - Generate Access Token (15 min) + Refresh Token  │
└─────────────────────────────────────────────────────┘
                        │
                        ↓
┌─────────────────────────────────────────────────────┐
│ 2. AUTHENTICATED REQUEST (with Access Token)        │
│    - JwtAuthenticationFilter extracts token         │
│    - Validate token signature + expiration           │
│    - Check TokenSession in DB (not revoked/expired)  │
│    - Set SecurityContext                             │
│    - Process request with user context               │
└─────────────────────────────────────────────────────┘
                        │
            ┌───────────┴───────────┐
            ↓                       ↓
    ┌─────────────────┐    ┌──────────────────┐
    │ Token Still OK  │    │ Token Expired    │
    │ Make requests   │    │ REFRESH Request  │
    └─────────────────┘    └──────────────────┘
                                   │
                                   ↓
            ┌─────────────────────────────────┐
            │ 3. REFRESH                       │
            │    - Send refreshToken           │
            │    - Verify in DB (not revoked) │
            │    - Generate new Access Token   │
            │    - Return new tokens           │
            └─────────────────────────────────┘
                        │
            ┌───────────┴───────────┐
            ↓                       ↓
    ┌──────────────────┐   ┌─────────────────┐
    │ New token valid  │   │ Refresh expired │
    │ Use it           │   │ Login again     │
    └──────────────────┘   └─────────────────┘
                                   │
                                   ↓
            ┌─────────────────────────────────┐
            │ 4. LOGOUT                        │
            │    - Revoke all sessions         │
            │    - Clear SecurityContext       │
            │    - Tokens invalid henceforth   │
            └─────────────────────────────────┘
```

## 📊 Test Scenarios

Mở file `gallery-api.http` và chạy các kịch bản kiểm thử:

### Kịch bản 1: Admin Login & View All Artworks
```http
POST /api/gallery/auth/login
→ Success: Get accessToken + refreshToken
→ GET /api/gallery/artworks
→ Success: See all 5 artworks (including unpublished)
```

### Kịch bản 2: Artist Login & View Public + Own
```http
POST /api/gallery/auth/login (artist1)
→ Success: Get accessToken + refreshToken
→ GET /api/gallery/artworks
→ Success: See 3 artworks (2 public + 1 own unpublished)
```

### Kịch bản 3: No Token -> 401
```http
GET /api/gallery/artworks
→ Error 401: Unauthorized (no token)
```

### Kịch bản 4: Logout & Old Token -> 401
```http
POST /api/gallery/auth/logout (with token)
→ Success: Logged out
→ GET /api/gallery/artworks (with old token)
→ Error 401: Token revoked (checked in DB)
```

## 🛠️ Development Setup

### Prerequisites
- Java 17+
- MySQL 8.0+
- Maven / Gradle

### Installation

1. **Clone & Setup Database**
   ```bash
   # MySQL should be running
   mysql -u root -p
   # Data initialization happens automatically via DataInitializer
   ```

2. **Configure Properties**
   ```bash
   # application.properties is already configured
   # Update if needed:
   spring.datasource.url=jdbc:mysql://localhost:3306/artwork_gallery
   spring.datasource.username=root
   spring.datasource.password=123456
   ```

3. **Run Application**
   ```bash
   ./gradlew bootRun
   # or
   mvn spring-boot:run
   ```

4. **Test API**
   - Open `gallery-api.http` in your IDE (IntelliJ IDEA, VS Code with REST Client)
   - Or use Postman/curl with the endpoints

## 🔒 Security Features

✅ **JWT with HMAC-SHA256**: Cryptographically signed tokens  
✅ **Token Revocation**: Sessions tracked in DB for logout support  
✅ **Stateless Architecture**: No session state in server memory  
✅ **Role-Based Access**: ROLE_ADMIN, ROLE_ARTIST with different permissions  
✅ **Password Hashing**: BCrypt password encoder  
✅ **Stream API**: No arrays in logic, using Stream for filtering  
✅ **Token Expiration**: Automatic expiry for access tokens  
✅ **Refresh Token Rotation**: New tokens on each refresh  

## ⚠️ Important Notes

1. **Secret Key**: Keep JWT secret key safe. Never commit actual secret in production.
2. **HTTPS**: Always use HTTPS in production to protect tokens in transit.
3. **Token Storage**: Store tokens securely on client (HttpOnly cookies preferred over localStorage).
4. **Token Scope**: Access Token has limited scope; use Refresh Token only when needed.
5. **Database**: Token sessions must be checked for status (revoked/expired).
6. **Stream API**: All filtering operations use Stream API (no arrays).

## 📝 File Structure

```
src/main/
├── java/com/example/bai2/
│   ├── controller/
│   │   ├── AuthController.java      # Login, refresh, logout endpoints
│   │   └── ArtworkController.java   # Get artworks endpoint
│   ├── service/
│   │   ├── AuthService.java         # Auth logic with Stream
│   │   ├── ArtworkService.java      # Art permission logic with Stream
│   │   └── JwtService.java          # JWT generation/validation
│   ├── model/
│   │   ├── Account.java             # User entity
│   │   ├── Role.java                # Role entity
│   │   ├── TokenSession.java        # JWT session tracking
│   │   └── Artwork.java             # Art entity
│   ├── dto/
│   │   ├── AuthResponse.java        # Login response
│   │   ├── ErrorResponse.java       # Error response format
│   │   └── ArtworkDto.java          # Art transfer object
│   ├── security/
│   │   └── JwtAuthenticationFilter.java  # JWT filter
│   ├── config/
│   │   ├── SecurityConfig.java      # Spring Security config
│   │   ├── JwtProperties.java       # JWT configuration
│   │   └── DataInitializer.java     # Test data setup
│   └── exception/
│       └── GlobalExceptionHandler.java  # Error handling
├── resources/
│   └── application.properties       # Configuration
└── test/
    └── (Unit & Integration tests)
```

## 📚 References

- [Spring Security Documentation](https://spring.io/projects/spring-security)
- [JWT Introduction (jwt.io)](https://jwt.io/)
- [JJWT Library](https://github.com/jwtk/jjwt)
- [Spring Boot JPA](https://spring.io/projects/spring-data-jpa)
- [Java Stream API](https://docs.oracle.com/javase/8/docs/api/java/util/stream/package-summary.html)

---

**Version**: 1.0  
**Last Updated**: 2026-06-08  
**Status**: ✅ Production Ready
