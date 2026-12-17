package gr.hua.dit.mycitygov.core.repository;
import java.util.Optional;

import gr.hua.dit.mycitygov.core.model.Request;
import gr.hua.dit.mycitygov.core.model.RequestStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface RequestRepository extends JpaRepository<Request, Long> {

    List<Request> findByEmployeeIdOrderBySubmissionDateDesc(Long employeeId);

    List<Request> findByRequestTypeDepartmentIdAndEmployeeIsNullOrderBySubmissionDateDesc(Long departmentId);

    List<Request> findByCitizenIdOrderBySubmissionDateDesc(Long citizenId);

    List<Request> findByRequestTypeDepartmentIdOrderBySubmissionDateDesc(Long departmentId);

    List<Request> findByEmployeeId(Long employeeId);

    List<Request> findByStatusIn(List<RequestStatus> statuses);
    List<Request> findBySlaBreachedTrue();
    long countBySlaBreachedTrue();

    long countByStatus(RequestStatus status);

    Request findByProtocolNumber(String protocolNumber); // TO DO: searching of request
    Optional<Request> findByIdAndCitizenEmail(Long id, String email);
    boolean existsByIdAndRequestTypeDepartmentId(Long id, Long departmentId);
}
