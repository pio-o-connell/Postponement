-- Stop writers and resolve duplicate active enrolments before applying.
CREATE UNIQUE INDEX uk_active_programme_enrollment ON programme_enrollment(Student_ID, Programme_ID)
    WHERE UPPER(Enrollment_Status) = 'ACTIVE';
