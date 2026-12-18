package com.sliit.companyg.feedback.repository;

import java.sql.SQLException;


public interface LecturerRepository {


    void deleteById(Long lecturerId) throws SQLException;
}
