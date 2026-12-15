package app.service;

import app.model.CheckedRow;
import java.util.*;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;

@Component
public class ValidationEngine {
    private static final Pattern EMAIL = Pattern.compile("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$", Pattern.UNICODE_CHARACTER_CLASS);

    public CheckedRow check(int number, String name, String email, String department, Set<String> accepted) {
        List<String> errors = new ArrayList<>();
        if (name.isEmpty()) errors.add("姓名不能为空");
        if (email.isEmpty()) errors.add("邮箱不能为空");
        else if (!EMAIL.matcher(email).matches()) errors.add("邮箱格式错误");

        // 只有通过前两步的记录才可以占用本批次的邮箱。
        if (errors.isEmpty() && !accepted.add(email.toLowerCase(Locale.ROOT))) {
            errors.add("邮箱重复");
        }
        return new CheckedRow(number, name, email, department, errors);
    }
}
