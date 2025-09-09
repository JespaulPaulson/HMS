// ========================================
// ENTITY CLASSES - MATCHING YOUR SCHEMA
// ========================================

// User Entity
@Entity
@Table(name = "users")
public class User {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long userId;
    
    @Column(unique = true, length = 50)
    private String username;
    
    @Column(unique = true, length = 100)
    private String email;
    
    @Column(length = 255)
    private String passwordHash;
    
    @Enumerated(EnumType.STRING)
    private UserType userType;
    
    @Column(name = "is_active")
    private Boolean isActive = true;
    
    private LocalDateTime createdAt;
    private LocalDateTime lastLogin;
    
    // Constructors, getters, setters
}

// Admin Entity
@Entity
@Table(name = "admins")
public class Admin {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long adminId;
    
    @Column(name = "user_id")
    private Integer userId;
    
    @Column(length = 100)
    private String name;
    
    @Column(length = 50)
    private String role = "hospital_admin";
    
    @Column(columnDefinition = "jsonb")
    private String permissions;
    
    private LocalDateTime createdAt;
    
    // Constructors, getters, setters
}

// Doctor Entity
@Entity
@Table(name = "doctors")
public class Doctor {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long doctorId;
    
    private String firstName;
    private String lastName;
    private String dept;
    
    @Enumerated(EnumType.STRING)
    private DoctorStatus status;
    
    @Column(name = "user_id")
    private Integer userId;
    
    // Constructors, getters, setters
}

// Patient Entity
@Entity
@Table(name = "patients")
public class Patient {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long patientId;
    
    private String firstName;
    private String lastName;
    private LocalDate dob;
    private String phoneNo;
    private String email;
    private String address;
    
    private LocalDateTime createdAt;
    
    @Column(name = "user_id")
    private Integer userId;
    
    // Constructors, getters, setters
}

// Appointment Entity
@Entity
@Table(name = "appointments")
public class Appointment {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long appointmentId;
    
    @Column(name = "patient_id")
    private Long patientId;
    
    @Column(name = "doctor_id")
    private Long doctorId;
    
    private LocalDate appointmentDate;
    private LocalTime appointmentTime;
    
    @Enumerated(EnumType.STRING)
    private AppointmentStatus status;
    
    // Constructors, getters, setters
}

// Room Entity
@Entity
@Table(name = "rooms")
public class Room {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long roomId;
    
    @Column(unique = true, length = 10)
    private String roomNumber;
    
    @Enumerated(EnumType.STRING)
    private RoomType roomType;
    
    private Integer floor;
    
    @Column(length = 20)
    private String wing;
    
    private Integer capacity = 1;
    
    @Enumerated(EnumType.STRING)
    private RoomStatus status;
    
    @Column(columnDefinition = "jsonb")
    private String amenities;
    
    @Column(precision = 10, scale = 2)
    private BigDecimal ratePerDay;
    
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    
    // Constructors, getters, setters
}

// Room Assignment Entity
@Entity
@Table(name = "room_assignments")
public class RoomAssignment {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long assignmentId;
    
    @Column(name = "room_id")
    private Integer roomId;
    
    @Column(name = "patient_id")
    private Integer patientId;
    
    @Column(name = "doctor_id")
    private Integer doctorId;
    
    private LocalDateTime admissionDate;
    private LocalDateTime dischargeDate;
    private LocalDate expectedDischargeDate;
    
    @Enumerated(EnumType.STRING)
    private AssignmentStatus status;
    
    private String admissionReason;
    private String notes;
    
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    
    // Constructors, getters, setters
}

// ========================================
// ADMIN SERVICE
// ========================================

@Service
@Transactional
public class AdminService {
    
    @Autowired
    private JdbcTemplate jdbcTemplate;
    
    @Autowired
    private PasswordEncoder passwordEncoder;
    
    // 1. Get all doctors overview
    public List<Map<String, Object>> getAllDoctorsOverview() {
        String query = """
            SELECT 
                d.doctor_id,
                CONCAT(d.first_name, ' ', d.last_name) as full_name,
                d.dept,
                d.status as doctor_status,
                u.email,
                u.is_active,
                u.last_login,
                COUNT(CASE WHEN a.appointment_date = CURRENT_DATE AND a.status = 'scheduled' THEN 1 END) as todays_appointments,
                COUNT(CASE WHEN a.status = 'completed' AND a.appointment_date >= CURRENT_DATE - INTERVAL '30 days' THEN 1 END) as monthly_completed
            FROM doctors d
            LEFT JOIN users u ON d.user_id = u.user_id
            LEFT JOIN appointments a ON d.doctor_id = a.doctor_id
            GROUP BY d.doctor_id, d.first_name, d.last_name, d.dept, d.status, u.email, u.is_active, u.last_login
            ORDER BY d.first_name, d.last_name
            """;
        
        return jdbcTemplate.queryForList(query);
    }
    
    // 2. Get all rooms overview
    public List<Map<String, Object>> getAllRoomsOverview() {
        String query = """
            SELECT 
                r.room_id,
                r.room_number,
                r.room_type,
                r.floor,
                r.wing,
                r.status,
                r.capacity,
                r.rate_per_day,
                CASE 
                    WHEN ra.assignment_id IS NOT NULL THEN CONCAT(p.first_name, ' ', p.last_name)
                    ELSE NULL 
                END as current_patient,
                CASE 
                    WHEN ra.assignment_id IS NOT NULL THEN CONCAT(d.first_name, ' ', d.last_name)
                    ELSE NULL 
                END as attending_doctor,
                ra.admission_date,
                ra.expected_discharge_date
            FROM rooms r
            LEFT JOIN room_assignments ra ON r.room_id = ra.room_id AND ra.status = 'active'
            LEFT JOIN patients p ON ra.patient_id = p.patient_id
            LEFT JOIN doctors d ON ra.doctor_id = d.doctor_id
            ORDER BY r.room_number
            """;
        
        return jdbcTemplate.queryForList(query);
    }
    
    // 3. Get room occupancy statistics
    public List<Map<String, Object>> getRoomOccupancyStats() {
        String query = """
            SELECT 
                room_type,
                COUNT(*) as total_rooms,
                SUM(CASE WHEN status = 'occupied' THEN 1 ELSE 0 END) as occupied_rooms,
                SUM(CASE WHEN status = 'available' THEN 1 ELSE 0 END) as available_rooms,
                ROUND(
                    (SUM(CASE WHEN status = 'occupied' THEN 1 ELSE 0 END) * 100.0 / COUNT(*)), 2
                ) as occupancy_rate
            FROM rooms
            GROUP BY room_type
            ORDER BY room_type
            """;
        
        return jdbcTemplate.queryForList(query);
    }
    
    // 4. Get all patients overview
    public List<Map<String, Object>> getAllPatientsOverview() {
        String query = """
            SELECT 
                p.patient_id,
                CONCAT(p.first_name, ' ', p.last_name) as full_name,
                p.phone_no,
                p.email,
                p.dob,
                p.address,
                p.created_at,
                COUNT(CASE WHEN a.status = 'completed' THEN 1 END) as total_visits,
                COUNT(CASE WHEN a.status = 'scheduled' AND a.appointment_date >= CURRENT_DATE THEN 1 END) as upcoming_appointments,
                MAX(a.appointment_date) as last_visit,
                CASE WHEN ra.assignment_id IS NOT NULL THEN r.room_number ELSE 'Not admitted' END as current_room
            FROM patients p
            LEFT JOIN appointments a ON p.patient_id = a.patient_id
            LEFT JOIN room_assignments ra ON p.patient_id = ra.patient_id AND ra.status = 'active'
            LEFT JOIN rooms r ON ra.room_id = r.room_id
            GROUP BY p.patient_id, p.first_name, p.last_name, p.phone_no, p.email, p.dob, p.address, p.created_at, ra.assignment_id, r.room_number
            ORDER BY p.first_name, p.last_name
            """;
        
        return jdbcTemplate.queryForList(query);
    }
    
    // 5. Add new doctor
    public Long addNewDoctor(String username, String email, String password, String firstName, 
                            String lastName, String dept) {
        
        // Insert user first
        String insertUserQuery = """
            INSERT INTO users (username, email, password_hash, user_type, is_active, created_at)
            VALUES (?, ?, ?, 'doctor', true, CURRENT_TIMESTAMP)
            RETURNING user_id
            """;
        
        Long userId = jdbcTemplate.queryForObject(insertUserQuery, Long.class, 
            username, email, passwordEncoder.encode(password));
        
        // Insert doctor
        String insertDoctorQuery = """
            INSERT INTO doctors (first_name, last_name, dept, status, user_id)
            VALUES (?, ?, ?, 'active', ?)
            RETURNING doctor_id
            """;
        
        Long doctorId = jdbcTemplate.queryForObject(insertDoctorQuery, Long.class,
            firstName, lastName, dept, userId);
        
        return doctorId;
    }
    
    // 6. Remove doctor (soft delete)
    public boolean removeDoctor(Long doctorId) {
        String updateUserQuery = """
            UPDATE users SET is_active = false 
            WHERE user_id = (SELECT user_id FROM doctors WHERE doctor_id = ?)
            """;
        
        String updateDoctorQuery = """
            UPDATE doctors SET status = 'inactive' WHERE doctor_id = ?
            """;
        
        String cancelAppointmentsQuery = """
            UPDATE appointments 
            SET status = 'cancelled'
            WHERE doctor_id = ? AND appointment_date >= CURRENT_DATE AND status = 'scheduled'
            """;
        
        int userUpdated = jdbcTemplate.update(updateUserQuery, doctorId);
        jdbcTemplate.update(updateDoctorQuery, doctorId);
        jdbcTemplate.update(cancelAppointmentsQuery, doctorId);
        
        return userUpdated > 0;
    }
    
    // 7. Get today's hospital statistics
    public Map<String, Object> getTodayStats() {
        String query = """
            SELECT 
                (SELECT COUNT(*) FROM appointments WHERE appointment_date = CURRENT_DATE) as todays_appointments,
                (SELECT COUNT(*) FROM rooms WHERE status = 'occupied') as occupied_rooms,
                (SELECT COUNT(*) FROM doctors d JOIN users u ON d.user_id = u.user_id WHERE u.is_active = true) as active_doctors,
                (SELECT COUNT(*) FROM patients) as total_patients
            """;
        
        return jdbcTemplate.queryForMap(query);
    }
}

// ========================================
// PATIENT SERVICE
// ========================================

@Service
@Transactional
public class PatientService {
    
    @Autowired
    private JdbcTemplate jdbcTemplate;
    
    // 1. Book an appointment
    public Long bookAppointment(Long patientId, Long doctorId, LocalDate appointmentDate, 
                               LocalTime appointmentTime) {
        
        // Check slot availability
        String checkQuery = """
            SELECT COUNT(*) FROM appointments 
            WHERE doctor_id = ? AND appointment_date = ? AND appointment_time = ?
            AND status IN ('scheduled')
            """;
        
        int conflictCount = jdbcTemplate.queryForObject(checkQuery, Integer.class, 
            doctorId, appointmentDate, appointmentTime);
        
        if (conflictCount > 0) {
            throw new RuntimeException("Time slot not available");
        }
        
        // Create appointment
        String insertQuery = """
            INSERT INTO appointments (patient_id, doctor_id, appointment_date, appointment_time, status)
            VALUES (?, ?, ?, ?, 'scheduled')
            RETURNING appointment_id
            """;
        
        Long appointmentId = jdbcTemplate.queryForObject(insertQuery, Long.class,
            patientId, doctorId, appointmentDate, appointmentTime);
        
        return appointmentId;
    }
    
    // 2. Reschedule appointment
    public boolean rescheduleAppointment(Long appointmentId, LocalDate newDate, LocalTime newTime) {
        
        // Get appointment details
        String getDoctorQuery = "SELECT doctor_id FROM appointments WHERE appointment_id = ?";
        Long doctorId = jdbcTemplate.queryForObject(getDoctorQuery, Long.class, appointmentId);
        
        // Check new slot availability
        String checkQuery = """
            SELECT COUNT(*) FROM appointments 
            WHERE doctor_id = ? AND appointment_date = ? AND appointment_time = ?
            AND status = 'scheduled' AND appointment_id != ?
            """;
        
        int conflictCount = jdbcTemplate.queryForObject(checkQuery, Integer.class, 
            doctorId, newDate, newTime, appointmentId);
        
        if (conflictCount > 0) {
            throw new RuntimeException("New time slot not available");
        }
        
        // Update appointment
        String updateQuery = """
            UPDATE appointments 
            SET appointment_date = ?, appointment_time = ?, status = 'rescheduled'
            WHERE appointment_id = ?
            """;
        
        int updated = jdbcTemplate.update(updateQuery, newDate, newTime, appointmentId);
        return updated > 0;
    }
    
    // 3. Cancel appointment
    public boolean cancelAppointment(Long appointmentId, Long patientId) {
        String query = """
            UPDATE appointments 
            SET status = 'cancelled'
            WHERE appointment_id = ? AND patient_id = ?
            """;
        
        int updated = jdbcTemplate.update(query, appointmentId, patientId);
        return updated > 0;
    }
    
    // 4. Book room
    public Long bookRoom(Long patientId, Long doctorId, String roomType, LocalDateTime admissionDate, 
                        LocalDate expectedDischargeDate, String admissionReason) {
        
        // Find available room
        String findRoomQuery = """
            SELECT room_id FROM rooms 
            WHERE room_type = ?::room_type_enum AND status = 'available'
            LIMIT 1
            """;
        
        List<Long> availableRooms = jdbcTemplate.queryForList(findRoomQuery, Long.class, roomType);
        
        if (availableRooms.isEmpty()) {
            throw new RuntimeException("No available rooms of type " + roomType);
        }
        
        Long roomId = availableRooms.get(0);
        
        // Create room assignment
        String insertQuery = """
            INSERT INTO room_assignments (room_id, patient_id, doctor_id, admission_date, expected_discharge_date, admission_reason, status, created_at, updated_at)
            VALUES (?, ?, ?, ?, ?, ?, 'active', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
            RETURNING assignment_id
            """;
        
        Long assignmentId = jdbcTemplate.queryForObject(insertQuery, Long.class,
            roomId, patientId, doctorId, admissionDate, expectedDischargeDate, admissionReason);
        
        return assignmentId;
    }
    
    // 5. View past appointment visits
    public List<Map<String, Object>> getPastAppointments(Long patientId) {
        String query = """
            SELECT 
                a.appointment_id,
                a.appointment_date,
                a.appointment_time,
                CONCAT(d.first_name, ' ', d.last_name) as doctor_name,
                d.dept,
                a.status
            FROM appointments a
            JOIN doctors d ON a.doctor_id = d.doctor_id
            WHERE a.patient_id = ? 
                AND a.status IN ('completed', 'cancelled')
            ORDER BY a.appointment_date DESC, a.appointment_time DESC
            """;
        
        return jdbcTemplate.queryForList(query, patientId);
    }
    
    // 6. View past room stays
    public List<Map<String, Object>> getPastRoomStays(Long patientId) {
        String query = """
            SELECT 
                ra.assignment_id,
                r.room_number,
                r.room_type,
                CONCAT(d.first_name, ' ', d.last_name) as doctor_name,
                ra.admission_date,
                ra.discharge_date,
                ra.admission_reason,
                ra.notes
            FROM room_assignments ra
            JOIN rooms r ON ra.room_id = r.room_id
            JOIN doctors d ON ra.doctor_id = d.doctor_id
            WHERE ra.patient_id = ? 
                AND ra.status = 'completed'
            ORDER BY ra.admission_date DESC
            """;
        
        return jdbcTemplate.queryForList(query, patientId);
    }
    
    // 7. Get upcoming appointments
    public List<Map<String, Object>> getUpcomingAppointments(Long patientId) {
        String query = """
            SELECT 
                a.appointment_id,
                a.appointment_date,
                a.appointment_time,
                CONCAT(d.first_name, ' ', d.last_name) as doctor_name,
                d.dept,
                a.status
            FROM appointments a
            JOIN doctors d ON a.doctor_id = d.doctor_id
            WHERE a.patient_id = ? 
                AND a.appointment_date >= CURRENT_DATE
                AND a.status IN ('scheduled', 'rescheduled')
            ORDER BY a.appointment_date, a.appointment_time
            """;
        
        return jdbcTemplate.queryForList(query, patientId);
    }
}

// ========================================
// DOCTOR SERVICE
// ========================================

@Service
@Transactional
public class DoctorService {
    
    @Autowired
    private JdbcTemplate jdbcTemplate;
    
    // 1. Get today's schedule
    public List<Map<String, Object>> getTodaySchedule(Long doctorId) {
        String query = """
            SELECT 
                a.appointment_id,
                a.appointment_time,
                CONCAT(p.first_name, ' ', p.last_name) as patient_name,
                p.phone_no as patient_phone,
                a.status
            FROM appointments a
            JOIN patients p ON a.patient_id = p.patient_id
            WHERE a.doctor_id = ? 
                AND a.appointment_date = CURRENT_DATE
                AND a.status IN ('scheduled', 'rescheduled')
            ORDER BY a.appointment_time
            """;
        
        return jdbcTemplate.queryForList(query, doctorId);
    }
    
    // 2. Get all incoming appointments
    public List<Map<String, Object>> getIncomingAppointments(Long doctorId) {
        String query = """
            SELECT 
                a.appointment_id,
                a.appointment_date,
                a.appointment_time,
                CONCAT(p.first_name, ' ', p.last_name) as patient_name,
                p.phone_no as patient_phone,
                p.dob,
                a.status,
                COUNT(past_a.appointment_id) as previous_visits
            FROM appointments a
            JOIN patients p ON a.patient_id = p.patient_id
            LEFT JOIN appointments past_a ON p.patient_id = past_a.patient_id 
                AND past_a.status = 'completed' 
                AND past_a.appointment_date < a.appointment_date
            WHERE a.doctor_id = ? 
                AND a.appointment_date >= CURRENT_DATE
                AND a.status IN ('scheduled', 'rescheduled')
            GROUP BY a.appointment_id, a.appointment_date, a.appointment_time, p.first_name, p.last_name, p.phone_no, p.dob, a.status
            ORDER BY a.appointment_date, a.appointment_time
            """;
        
        return jdbcTemplate.queryForList(query, doctorId);
    }
    
    // 3. Get all completed appointments
    public List<Map<String, Object>> getCompletedAppointments(Long doctorId) {
        String query = """
            SELECT 
                a.appointment_id,
                a.appointment_date,
                a.appointment_time,
                CONCAT(p.first_name, ' ', p.last_name) as patient_name,
                p.phone_no as patient_phone,
                a.status
            FROM appointments a
            JOIN patients p ON a.patient_id = p.patient_id
            WHERE a.doctor_id = ? 
                AND a.status = 'completed'
            ORDER BY a.appointment_date DESC, a.appointment_time DESC
            """;
        
        return jdbcTemplate.queryForList(query, doctorId);
    }
    
    // 4. Mark appointment as completed
    public boolean markAppointmentCompleted(Long appointmentId, Long doctorId) {
        String query = """
            UPDATE appointments 
            SET status = 'completed'
            WHERE appointment_id = ? AND doctor_id = ?
            """;
        
        int updated = jdbcTemplate.update(query, appointmentId, doctorId);
        return updated > 0;
    }
    
    // 5. Get current room patients
    public List<Map<String, Object>> getCurrentRoomPatients(Long doctorId) {
        String query = """
            SELECT 
                ra.assignment_id,
                r.room_number,
                r.room_type,
                CONCAT(p.first_name, ' ', p.last_name) as patient_name,
                p.phone_no as patient_phone,
                ra.admission_date,
                ra.expected_discharge_date,
                ra.admission_reason,
                ra.notes
            FROM room_assignments ra
            JOIN rooms r ON ra.room_id = r.room_id
            JOIN patients p ON ra.patient_id = p.patient_id
            WHERE ra.doctor_id = ? 
                AND ra.status = 'active'
            ORDER BY ra.admission_date
            """;
        
        return jdbcTemplate.queryForList(query, doctorId);
    }
    
    // 6. Discharge patient
    public boolean dischargePatient(Long assignmentId, Long doctorId, String notes) {
        String query = """
            UPDATE room_assignments 
            SET status = 'completed', discharge_date = CURRENT_TIMESTAMP, notes = ?, updated_at = CURRENT_TIMESTAMP
            WHERE assignment_id = ? AND doctor_id = ?
            """;
        
        int updated = jdbcTemplate.update(query, notes, assignmentId, doctorId);
        return updated > 0;
    }
    
    // 7. Get doctor statistics
    public Map<String, Object> getDoctorStats(Long doctorId) {
        String query = """
            SELECT 
                COUNT(CASE WHEN appointment_date = CURRENT_DATE AND status IN ('scheduled', 'rescheduled') THEN 1 END) as todays_appointments,
                COUNT(CASE WHEN status = 'completed' AND appointment_date >= CURRENT_DATE - INTERVAL '30 days' THEN 1 END) as monthly_completed,
                COUNT(CASE WHEN status = 'completed' THEN 1 END) as total_completed,
                (SELECT COUNT(*) FROM room_assignments WHERE doctor_id = ? AND status = 'active') as current_patients
            FROM appointments 
            WHERE doctor_id = ?
            """;
        
        return jdbcTemplate.queryForMap(query, doctorId, doctorId);
    }
}

// ========================================
// ENUMS
// ========================================

public enum AppointmentStatus {
    SCHEDULED, COMPLETED, CANCELLED, RESCHEDULED, NO_SHOW
}

public enum RoomType {
    GENERAL, ICU, SURGERY, PRIVATE, EMERGENCY, MATERNITY
}

public enum RoomStatus {
    AVAILABLE, OCCUPIED, MAINTENANCE, RESERVED, OUT_OF_SERVICE
}

public enum AssignmentStatus {
    ACTIVE, COMPLETED, CANCELLED, TRANSFERRED
}

public enum UserType {
    ADMIN, DOCTOR, PATIENT
}

public enum DoctorStatus {
    ACTIVE, INACTIVE, ON_LEAVE
}