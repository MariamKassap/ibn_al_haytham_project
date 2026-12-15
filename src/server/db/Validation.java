package server.db;

/**
 * Server-side input checks. The client validates too, but the server must never trust the client:
 * someone could write their own client and send anything.
 */
final class Validation {
    private Validation() {}

    static void notEmpty(String value, String field) throws BusinessException {
        if (value == null || value.isBlank()) throw new BusinessException(field + " is required");
    }

    static void password(String p) throws BusinessException {
        if (p == null || p.length() < 4) throw new BusinessException("Password must be at least 4 characters");
    }

    static void email(String e) throws BusinessException {
        if (e != null && !e.isBlank() && !e.trim().matches("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")) {
            throw new BusinessException("Invalid e-mail address");
        }
    }

    static void role(String r) throws BusinessException {
        if (!"STUDENT".equals(r) && !"INSTRUCTOR".equals(r) && !"ADMIN".equals(r)) {
            throw new BusinessException("Role must be STUDENT, INSTRUCTOR or ADMIN");
        }
    }

    static int academicYear(String y) throws BusinessException {
        try {
            int year = Integer.parseInt(y.trim());
            if (year < 1 || year > 5) throw new NumberFormatException();
            return year;
        } catch (NumberFormatException | NullPointerException e) {
            throw new BusinessException("Academic year must be a number from 1 to 5");
        }
    }

    static int positiveInt(String v, String field) throws BusinessException {
        try {
            int n = Integer.parseInt(v.trim());
            if (n <= 0) throw new NumberFormatException();
            return n;
        } catch (NumberFormatException | NullPointerException e) {
            throw new BusinessException(field + " must be a positive whole number");
        }
    }

    static double grade(String g) throws BusinessException {
        try {
            double d = Double.parseDouble(g.trim());
            if (d < 0 || d > 100) throw new NumberFormatException();
            return d;
        } catch (NumberFormatException | NullPointerException e) {
            throw new BusinessException("Grade must be a number from 0 to 100");
        }
    }
}
