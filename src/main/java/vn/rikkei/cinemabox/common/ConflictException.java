package vn.rikkei.cinemabox.common;

/** Trùng dữ liệu duy nhất (409 CONFLICT). */
public class ConflictException extends RuntimeException {

    public ConflictException(String message) {
        super(message);
    }
}

