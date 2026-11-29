package model;

/*
* Representa os dados recuperados do banco
* no momento da autenticação.
* */
public class AuthenticatedUser {

    private final int userId;
    private final int employeeId;
    private final String username;
    private final String passwordHash;
    private final boolean userActive;
    private final boolean employeeActive;
    private final String employeeName;
    private final String roleName;

    public AuthenticatedUser(
            int userId,
            int employeeId,
            String username,
            String passwordHash,
            boolean userActive,
            boolean employeeActive,
            String employeeName,
            String roleName
    ) {
        this.userId = userId;
        this.employeeId = employeeId;
        this.username = username;
        this.passwordHash = passwordHash;
        this.userActive = userActive;
        this.employeeActive = employeeActive;
        this.employeeName = employeeName;
        this.roleName = roleName;
    }

    public int getUserId() { return userId; }
    public int getEmployeeId() { return employeeId; }
    public String getUsername() { return username; }
    public String getPasswordHash() { return passwordHash; }
    public boolean isUserActive() { return userActive; }
    public boolean isEmployeeActive() { return employeeActive; }
    public String getEmployeeName() { return employeeName; }
    public String getRoleName() { return roleName; }
}