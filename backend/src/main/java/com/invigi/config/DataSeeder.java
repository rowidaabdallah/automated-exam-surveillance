package com.invigi.config;

import com.invigi.model.Alert;
import com.invigi.model.AlertStatus;
import com.invigi.model.Camera;
import com.invigi.model.CameraStatus;
import com.invigi.model.Classroom;
import com.invigi.model.ClassroomStatus;
import com.invigi.model.Detection;
import com.invigi.model.ExamSession;
import com.invigi.model.Role;
import com.invigi.model.SessionStatus;
import com.invigi.model.User;
import com.invigi.repository.AlertRepository;
import com.invigi.repository.CameraRepository;
import com.invigi.repository.ClassroomRepository;
import com.invigi.repository.DetectionRepository;
import com.invigi.repository.ExamSessionRepository;
import com.invigi.repository.UserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

@Component
public class DataSeeder implements CommandLineRunner {

    private final UserRepository userRepository;
    private final ClassroomRepository classroomRepository;
    private final CameraRepository cameraRepository;
    private final ExamSessionRepository examSessionRepository;
    private final DetectionRepository detectionRepository;
    private final AlertRepository alertRepository;
    private final PasswordEncoder passwordEncoder;
    private final boolean seedEnabled;

    public DataSeeder(UserRepository userRepository,
                      ClassroomRepository classroomRepository,
                      CameraRepository cameraRepository,
                      ExamSessionRepository examSessionRepository,
                      DetectionRepository detectionRepository,
                      AlertRepository alertRepository,
                      PasswordEncoder passwordEncoder,
                      @Value("${invigi.seed.enabled:true}") boolean seedEnabled) {
        this.userRepository = userRepository;
        this.classroomRepository = classroomRepository;
        this.cameraRepository = cameraRepository;
        this.examSessionRepository = examSessionRepository;
        this.detectionRepository = detectionRepository;
        this.alertRepository = alertRepository;
        this.passwordEncoder = passwordEncoder;
        this.seedEnabled = seedEnabled;
    }

    @Override
    @Transactional
    public void run(String... args) {
        if (!seedEnabled || userRepository.count() > 0) {
            return;
        }

        User admin = createUser("Yassen Samer", "admin@invigi.com", "Admin@12345", Role.ADMIN);
        User proctor = createUser("Sara Ahmed", "proctor@invigi.com", "Proctor@12345", Role.PROCTOR);

        Classroom classroomA = createClassroom("Classroom A", "Building A", 40, ClassroomStatus.AVAILABLE);
        Classroom classroomB = createClassroom("Classroom B", "Building B", 30, ClassroomStatus.AVAILABLE);
        createClassroom("Classroom C", "Building A", 25, ClassroomStatus.UNAVAILABLE);

        createCamera("CAM-01", "rtsp://demo.local/classroom-a/cam-1", CameraStatus.ONLINE, classroomA);
        createCamera("CAM-02", "rtsp://demo.local/classroom-a/cam-2", CameraStatus.ONLINE, classroomA);
        createCamera("CAM-03", "rtsp://demo.local/classroom-b/cam-1", CameraStatus.ONLINE, classroomB);
        createCamera("CAM-04", "rtsp://demo.local/classroom-b/cam-2", CameraStatus.OFFLINE, classroomB);

        Camera cameraA1 = cameraRepository.findByClassroomIdOrderByNameAsc(classroomA.getId()).get(0);

        ExamSession completed = new ExamSession();
        completed.setClassroom(classroomA);
        completed.setStartedBy(proctor);
        completed.setStartTime(Instant.now().minus(3, ChronoUnit.HOURS));
        completed.setEndTime(Instant.now().minus(2, ChronoUnit.HOURS));
        completed.setStatus(SessionStatus.COMPLETED);
        examSessionRepository.save(completed);

        Detection firstDetection = createDetection(completed, cameraA1, "5", "cell phone", 0.94, 170);
        createDetection(completed, cameraA1, "7", "book", 0.55, 120);

        Alert confirmed = new Alert();
        confirmed.setSession(completed);
        confirmed.setCamera(cameraA1);
        confirmed.setTrackingId(firstDetection.getTrackingId());
        confirmed.setObjectType(firstDetection.getObjectType());
        confirmed.setConfidence(firstDetection.getConfidence());
        confirmed.setDetectedAt(firstDetection.getDetectedAt());
        confirmed.setStatus(AlertStatus.CONFIRMED);
        confirmed.setReviewedBy(admin);
        confirmed.setReviewedAt(Instant.now().minus(90, ChronoUnit.MINUTES));
        alertRepository.save(confirmed);
    }

    private User createUser(String fullName, String email, String rawPassword, Role role) {
        User user = new User();
        user.setFullName(fullName);
        user.setEmail(email);
        user.setPassword(passwordEncoder.encode(rawPassword));
        user.setRole(role);
        user.setActive(true);
        user.setCreatedAt(Instant.now());
        return userRepository.save(user);
    }

    private Classroom createClassroom(String name, String building, int capacity, ClassroomStatus status) {
        Classroom classroom = new Classroom();
        classroom.setName(name);
        classroom.setBuilding(building);
        classroom.setCapacity(capacity);
        classroom.setStatus(status);
        return classroomRepository.save(classroom);
    }

    private Camera createCamera(String name, String streamUrl, CameraStatus status, Classroom classroom) {
        Camera camera = new Camera();
        camera.setName(name);
        camera.setStreamUrl(streamUrl);
        camera.setStatus(status);
        camera.setClassroom(classroom);
        return cameraRepository.save(camera);
    }

    private Detection createDetection(ExamSession session, Camera camera, String trackingId,
                                      String objectType, double confidence, int minutesAgo) {
        Detection detection = new Detection();
        detection.setSession(session);
        detection.setCamera(camera);
        detection.setTrackingId(trackingId);
        detection.setObjectType(objectType);
        detection.setConfidence(confidence);
        detection.setDetectedAt(Instant.now().minus(minutesAgo, ChronoUnit.MINUTES));
        detection.setCreatedAt(Instant.now().minus(minutesAgo, ChronoUnit.MINUTES));
        return detectionRepository.save(detection);
    }
}
