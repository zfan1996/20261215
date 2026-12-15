package app.dto;

public final class ApiResponse<T> {
    public final boolean success;
    public final T data;
    public final String message;

    private ApiResponse(T data, String message) {
        this.success = message == null;
        this.data = data;
        this.message = message;
    }

    public static <T> ApiResponse<T> ok(T data) {
        return new ApiResponse<>(data, null);
    }

    public static ApiResponse<Void> error(String message) {
        return new ApiResponse<>(null, message);
    }
}
