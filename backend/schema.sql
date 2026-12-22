IF DB_ID(N'invigi') IS NULL
    CREATE DATABASE invigi COLLATE Arabic_100_CI_AS;
GO

USE invigi;
GO

IF OBJECT_ID(N'dbo.app_users', N'U') IS NULL
CREATE TABLE dbo.app_users (
    id BIGINT IDENTITY(1,1) NOT NULL,
    full_name VARCHAR(120) NOT NULL,
    email VARCHAR(160) NOT NULL,
    password VARCHAR(100) NOT NULL,
    role VARCHAR(20) NOT NULL,
    active BIT NOT NULL,
    created_at DATETIMEOFFSET(6) NOT NULL,
    CONSTRAINT PK_app_users PRIMARY KEY (id),
    CONSTRAINT CK_app_users_role CHECK (role IN ('ADMIN', 'PROCTOR'))
);
GO

IF NOT EXISTS (SELECT 1 FROM sys.objects WHERE name = N'UX_app_users_email' AND type = N'UQ')
    ALTER TABLE dbo.app_users ADD CONSTRAINT UX_app_users_email UNIQUE (email);
GO

IF OBJECT_ID(N'dbo.classrooms', N'U') IS NULL
CREATE TABLE dbo.classrooms (
    id BIGINT IDENTITY(1,1) NOT NULL,
    name VARCHAR(120) NOT NULL,
    building VARCHAR(120) NULL,
    capacity INT NULL,
    status VARCHAR(20) NOT NULL,
    CONSTRAINT PK_classrooms PRIMARY KEY (id),
    CONSTRAINT CK_classrooms_status CHECK (status IN ('AVAILABLE', 'UNAVAILABLE', 'IN_SESSION'))
);
GO

IF OBJECT_ID(N'dbo.cameras', N'U') IS NULL
CREATE TABLE dbo.cameras (
    id BIGINT IDENTITY(1,1) NOT NULL,
    name VARCHAR(120) NOT NULL,
    stream_url VARCHAR(500) NOT NULL,
    status VARCHAR(20) NOT NULL,
    classroom_id BIGINT NOT NULL,
    CONSTRAINT PK_cameras PRIMARY KEY (id),
    CONSTRAINT CK_cameras_status CHECK (status IN ('ONLINE', 'OFFLINE'))
);
GO

IF OBJECT_ID(N'dbo.exam_sessions', N'U') IS NULL
CREATE TABLE dbo.exam_sessions (
    id BIGINT IDENTITY(1,1) NOT NULL,
    classroom_id BIGINT NOT NULL,
    started_by_id BIGINT NOT NULL,
    start_time DATETIMEOFFSET(6) NOT NULL,
    end_time DATETIMEOFFSET(6) NULL,
    status VARCHAR(20) NOT NULL,
    CONSTRAINT PK_exam_sessions PRIMARY KEY (id),
    CONSTRAINT CK_exam_sessions_status CHECK (status IN ('SCHEDULED', 'ACTIVE', 'COMPLETED'))
);
GO

IF OBJECT_ID(N'dbo.detections', N'U') IS NULL
CREATE TABLE dbo.detections (
    id BIGINT IDENTITY(1,1) NOT NULL,
    session_id BIGINT NOT NULL,
    camera_id BIGINT NOT NULL,
    tracking_id VARCHAR(100) NOT NULL,
    object_type VARCHAR(100) NOT NULL,
    confidence FLOAT NOT NULL,
    detected_at DATETIMEOFFSET(6) NOT NULL,
    created_at DATETIMEOFFSET(6) NOT NULL,
    CONSTRAINT PK_detections PRIMARY KEY (id)
);
GO

IF OBJECT_ID(N'dbo.alerts', N'U') IS NULL
CREATE TABLE dbo.alerts (
    id BIGINT IDENTITY(1,1) NOT NULL,
    session_id BIGINT NOT NULL,
    camera_id BIGINT NOT NULL,
    tracking_id VARCHAR(100) NOT NULL,
    object_type VARCHAR(100) NOT NULL,
    confidence FLOAT NOT NULL,
    detected_at DATETIMEOFFSET(6) NOT NULL,
    status VARCHAR(20) NOT NULL,
    reviewed_by_id BIGINT NULL,
    reviewed_at DATETIMEOFFSET(6) NULL,
    created_at DATETIMEOFFSET(6) NOT NULL,
    CONSTRAINT PK_alerts PRIMARY KEY (id),
    CONSTRAINT CK_alerts_status CHECK (status IN ('PENDING', 'REVIEWED', 'CONFIRMED', 'FALSE_POSITIVE'))
);
GO

IF OBJECT_ID(N'dbo.activity_logs', N'U') IS NULL
CREATE TABLE dbo.activity_logs (
    id BIGINT IDENTITY(1,1) NOT NULL,
    user_id BIGINT NULL,
    activity VARCHAR(500) NOT NULL,
    logged_at DATETIMEOFFSET(6) NOT NULL,
    CONSTRAINT PK_activity_logs PRIMARY KEY (id)
);
GO

IF NOT EXISTS (SELECT 1 FROM sys.foreign_keys WHERE name = N'FK_cameras_classroom')
    ALTER TABLE dbo.cameras ADD CONSTRAINT FK_cameras_classroom
        FOREIGN KEY (classroom_id) REFERENCES dbo.classrooms (id);
GO

IF NOT EXISTS (SELECT 1 FROM sys.foreign_keys WHERE name = N'FK_exam_sessions_classroom')
    ALTER TABLE dbo.exam_sessions ADD CONSTRAINT FK_exam_sessions_classroom
        FOREIGN KEY (classroom_id) REFERENCES dbo.classrooms (id);
GO

IF NOT EXISTS (SELECT 1 FROM sys.foreign_keys WHERE name = N'FK_exam_sessions_started_by')
    ALTER TABLE dbo.exam_sessions ADD CONSTRAINT FK_exam_sessions_started_by
        FOREIGN KEY (started_by_id) REFERENCES dbo.app_users (id);
GO

IF NOT EXISTS (SELECT 1 FROM sys.foreign_keys WHERE name = N'FK_detections_session')
    ALTER TABLE dbo.detections ADD CONSTRAINT FK_detections_session
        FOREIGN KEY (session_id) REFERENCES dbo.exam_sessions (id);
GO

IF NOT EXISTS (SELECT 1 FROM sys.foreign_keys WHERE name = N'FK_detections_camera')
    ALTER TABLE dbo.detections ADD CONSTRAINT FK_detections_camera
        FOREIGN KEY (camera_id) REFERENCES dbo.cameras (id);
GO

IF NOT EXISTS (SELECT 1 FROM sys.foreign_keys WHERE name = N'FK_alerts_session')
    ALTER TABLE dbo.alerts ADD CONSTRAINT FK_alerts_session
        FOREIGN KEY (session_id) REFERENCES dbo.exam_sessions (id);
GO

IF NOT EXISTS (SELECT 1 FROM sys.foreign_keys WHERE name = N'FK_alerts_camera')
    ALTER TABLE dbo.alerts ADD CONSTRAINT FK_alerts_camera
        FOREIGN KEY (camera_id) REFERENCES dbo.cameras (id);
GO

IF NOT EXISTS (SELECT 1 FROM sys.foreign_keys WHERE name = N'FK_alerts_reviewed_by')
    ALTER TABLE dbo.alerts ADD CONSTRAINT FK_alerts_reviewed_by
        FOREIGN KEY (reviewed_by_id) REFERENCES dbo.app_users (id);
GO

IF NOT EXISTS (SELECT 1 FROM sys.foreign_keys WHERE name = N'FK_activity_logs_user')
    ALTER TABLE dbo.activity_logs ADD CONSTRAINT FK_activity_logs_user
        FOREIGN KEY (user_id) REFERENCES dbo.app_users (id);
GO

IF NOT EXISTS (SELECT 1 FROM sys.indexes WHERE name = N'IX_cameras_classroom' AND object_id = OBJECT_ID(N'dbo.cameras'))
    CREATE INDEX IX_cameras_classroom ON dbo.cameras (classroom_id);
GO

IF NOT EXISTS (SELECT 1 FROM sys.indexes WHERE name = N'IX_exam_sessions_classroom' AND object_id = OBJECT_ID(N'dbo.exam_sessions'))
    CREATE INDEX IX_exam_sessions_classroom ON dbo.exam_sessions (classroom_id);
GO

IF NOT EXISTS (SELECT 1 FROM sys.indexes WHERE name = N'IX_exam_sessions_status' AND object_id = OBJECT_ID(N'dbo.exam_sessions'))
    CREATE INDEX IX_exam_sessions_status ON dbo.exam_sessions (status);
GO

IF NOT EXISTS (SELECT 1 FROM sys.indexes WHERE name = N'UX_exam_sessions_active_classroom' AND object_id = OBJECT_ID(N'dbo.exam_sessions'))
    CREATE UNIQUE INDEX UX_exam_sessions_active_classroom ON dbo.exam_sessions (classroom_id) WHERE status = 'ACTIVE';
GO

IF NOT EXISTS (SELECT 1 FROM sys.indexes WHERE name = N'IX_detections_session' AND object_id = OBJECT_ID(N'dbo.detections'))
    CREATE INDEX IX_detections_session ON dbo.detections (session_id);
GO

IF NOT EXISTS (SELECT 1 FROM sys.indexes WHERE name = N'IX_alerts_session' AND object_id = OBJECT_ID(N'dbo.alerts'))
    CREATE INDEX IX_alerts_session ON dbo.alerts (session_id);
GO

IF NOT EXISTS (SELECT 1 FROM sys.indexes WHERE name = N'IX_alerts_status' AND object_id = OBJECT_ID(N'dbo.alerts'))
    CREATE INDEX IX_alerts_status ON dbo.alerts (status);
GO

IF NOT EXISTS (SELECT 1 FROM sys.indexes WHERE name = N'IX_activity_logs_logged_at' AND object_id = OBJECT_ID(N'dbo.activity_logs'))
    CREATE INDEX IX_activity_logs_logged_at ON dbo.activity_logs (logged_at DESC);
GO

IF NOT EXISTS (SELECT 1 FROM dbo.app_users WHERE email = N'admin@invigi.com')
INSERT INTO dbo.app_users (full_name, email, password, role, active, created_at)
VALUES (N'Yassen Samer', N'admin@invigi.com', N'$2a$10$GFBOHk9pxIhOZlEU2FrYLuzDH0QnqS56yorYWghfPJGQE2aj1h8Xq', N'ADMIN', 1, SYSDATETIMEOFFSET());
GO

IF NOT EXISTS (SELECT 1 FROM dbo.app_users WHERE email = N'proctor@invigi.com')
INSERT INTO dbo.app_users (full_name, email, password, role, active, created_at)
VALUES (N'Sara Ahmed', N'proctor@invigi.com', N'$2a$10$diITrnd8plH6lma9Zzd4Aub1kEv2IVgWohngrBdfcu4uroDafm9Re', N'PROCTOR', 1, SYSDATETIMEOFFSET());
GO

IF NOT EXISTS (SELECT 1 FROM dbo.classrooms WHERE name = N'Classroom A')
INSERT INTO dbo.classrooms (name, building, capacity, status)
VALUES (N'Classroom A', N'Building A', 40, N'AVAILABLE');
GO

IF NOT EXISTS (SELECT 1 FROM dbo.classrooms WHERE name = N'Classroom B')
INSERT INTO dbo.classrooms (name, building, capacity, status)
VALUES (N'Classroom B', N'Building B', 30, N'AVAILABLE');
GO

IF NOT EXISTS (SELECT 1 FROM dbo.cameras WHERE name = N'CAM-01')
INSERT INTO dbo.cameras (name, stream_url, status, classroom_id)
SELECT N'CAM-01', N'rtsp://demo.local/classroom-a/cam-1', N'ONLINE', id FROM dbo.classrooms WHERE name = N'Classroom A';
GO

IF NOT EXISTS (SELECT 1 FROM dbo.cameras WHERE name = N'CAM-02')
INSERT INTO dbo.cameras (name, stream_url, status, classroom_id)
SELECT N'CAM-02', N'rtsp://demo.local/classroom-a/cam-2', N'ONLINE', id FROM dbo.classrooms WHERE name = N'Classroom A';
GO
