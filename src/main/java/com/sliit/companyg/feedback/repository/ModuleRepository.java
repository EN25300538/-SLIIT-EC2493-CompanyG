package com.sliit.companyg.feedback.repository;

import java.sql.SQLException;


public interface ModuleRepository {


    void deleteById(Long moduleId) throws SQLException;
}
