package almoxarifado.service;

import almoxarifado.exception.EntityNotFoundException;
import almoxarifado.exception.OperationErrorException;
import almoxarifado.exception.PasswordInvalidException;
import almoxarifado.exception.UnauthorizedAccessException;
import almoxarifado.model.Role;
import almoxarifado.model.UserEntity;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.regex.Pattern;

public class UserService {
    private static final /*@ spec_public @*/ String EMAIL_REGEX = "^[a-zA-Z0-9._%+-]+@gmail\\.com$";
    private static final /*@ spec_public @*/ int MIN_PASSWORD_LENGTH = 5;

    private final /*@ spec_public @*/ List<UserEntity> users = new ArrayList<>();
    private /*@ spec_public @*/ long nextId = 1;

    // A lista só cresce (a desativação é lógica), então os ids são sequenciais: o i-ésimo usuário tem id i + 1.
    //@ public invariant nextId == users.size() + 1;
    //@ public invariant (\forall int i; 0 <= i && i < users.size(); users.values[i] != null && users.values[i].id == i + 1);
    //@ public initially nextId == 1 && users.size() == 0;
    //@ public constraint nextId >= \old(nextId) && users.size() >= \old(users.size());

    /** Cadastra um usuário comum (já ativo). */
    /*@ public exceptional_behavior
      @   requires name == null || Search.isBlank(name);
      @   assignable \nothing;
      @   signals_only OperationErrorException;
      @ also public exceptional_behavior
      @   requires name != null && !Search.isBlank(name);
      @   requires email == null || !Pattern.matches(EMAIL_REGEX, email);
      @   assignable \nothing;
      @   signals_only OperationErrorException;
      @ also public exceptional_behavior
      @   requires name != null && !Search.isBlank(name) && email != null && Pattern.matches(EMAIL_REGEX, email);
      @   requires password == null || password.length() < MIN_PASSWORD_LENGTH;
      @   assignable \nothing;
      @   signals_only PasswordInvalidException;
      @ also public exceptional_behavior
      @   requires name != null && !Search.isBlank(name) && email != null && Pattern.matches(EMAIL_REGEX, email)
      @            && password != null && password.length() >= MIN_PASSWORD_LENGTH;
      @   requires (\forall int i; 0 <= i && i < users.size(); users.get(i) != null);
      @   requires (\exists int i; 0 <= i && i < users.size(); users.get(i).email.equals(email));
      @   assignable \nothing;
      @   signals_only OperationErrorException;
      @ also public normal_behavior
      @   requires name != null && !Search.isBlank(name) && email != null && Pattern.matches(EMAIL_REGEX, email)
      @            && password != null && password.length() >= MIN_PASSWORD_LENGTH;
      @   requires (\forall int i; 0 <= i && i < users.size(); users.get(i) != null);
      @   requires (\forall int i; 0 <= i && i < users.size(); !users.get(i).email.equals(email));
      @   requires nextId < Long.MAX_VALUE;
      @   assignable nextId, users.values;
      @   ensures \fresh(\result) && users.contains(\result);
      @   ensures users.size() == \old(users.size()) + 1;
      @   ensures \result.id == \old(nextId) && nextId == \old(nextId) + 1;
      @   ensures \result.name == name && \result.email == email;
      @   ensures \result.passwordHash.equals(\old(hash(password)));
      @   ensures \result.role == Role.USER && \result.active;
      @*/
    public UserEntity save(/*@ nullable @*/ String name, /*@ nullable @*/ String email,
                           /*@ nullable @*/ String password) {
        validateNewUser(name, email, password);
        requireNewEmail(findByEmailOrNull(email), email);

        // Calculado antes do nextId++: depois de uma escrita no heap o ESC não liga o hash ao \old do contrato.
        String passwordHash = hash(password);
        UserEntity user = new UserEntity(nextId++, name, email, passwordHash, Role.USER);
        users.add(user);

        return user;
    }

    /*@ public exceptional_behavior
      @   requires (\forall int i; 0 <= i && i < users.size(); users.get(i) != null);
      @   requires (\forall int i; 0 <= i && i < users.size(); !users.get(i).email.equals(email));
      @   signals_only EntityNotFoundException;
      @ also public exceptional_behavior
      @   requires (\forall int i; 0 <= i && i < users.size(); users.get(i) != null);
      @   requires (\exists int i; 0 <= i && i < users.size(); users.get(i).email.equals(email));
      @   old UserEntity target = findByEmailOrNull(email);
      @   requires !target.active;
      @   signals_only UnauthorizedAccessException;
      @ also public exceptional_behavior
      @   requires (\forall int i; 0 <= i && i < users.size(); users.get(i) != null);
      @   requires (\exists int i; 0 <= i && i < users.size(); users.get(i).email.equals(email));
      @   old UserEntity target = findByEmailOrNull(email);
      @   requires target.active && !target.passwordHash.equals(hash(password));
      @   signals_only PasswordInvalidException;
      @ also public normal_behavior
      @   requires (\forall int i; 0 <= i && i < users.size(); users.get(i) != null);
      @   requires (\exists int i; 0 <= i && i < users.size(); users.get(i).email.equals(email));
      @   old UserEntity target = findByEmailOrNull(email);
      @   requires target.active && target.passwordHash.equals(hash(password));
      @   ensures \result == target;
      @*/
    public /*@ pure @*/ UserEntity authenticate(String email, String password) {
        /*@ nullable @*/ UserEntity user = findByEmailOrNull(email);
        requireActiveUser(user);
        if (!user.getPasswordHash().equals(hash(password))) {
            throw new PasswordInvalidException("Credenciais inválidas");
        }
        return user;
    }

    /*@ public normal_behavior
      @   requires (\forall int i; 0 <= i && i < users.size(); users.get(i) != null);
      @   requires (\exists int i; 0 <= i && i < users.size(); users.get(i).id == id);
      @   ensures users.contains(\result) && \result.id == id;
      @   ensures (\exists int i; 0 <= i && i < users.size(); users.get(i) == \result
      @               && (\forall int k; 0 <= k && k < i; users.get(k).id != id));
      @ also public exceptional_behavior
      @   requires (\forall int i; 0 <= i && i < users.size(); users.get(i) != null);
      @   requires (\forall int i; 0 <= i && i < users.size(); users.get(i).id != id);
      @   signals_only EntityNotFoundException;
      @*/
    public /*@ spec_pure @*/ UserEntity findById(long id) {
        /*@ nullable @*/ UserEntity user = findByIdOrNull(id);
        requireFound(user, id);
        return user;
    }

    /*@ public normal_behavior
      @   requires (\forall int i; 0 <= i && i < users.size(); users.get(i) != null);
      @   requires (\exists int i; 0 <= i && i < users.size(); users.get(i).email.equals(email));
      @   ensures users.contains(\result) && \result.email.equals(email);
      @ also public exceptional_behavior
      @   requires (\forall int i; 0 <= i && i < users.size(); users.get(i) != null);
      @   requires (\forall int i; 0 <= i && i < users.size(); !users.get(i).email.equals(email));
      @   signals_only EntityNotFoundException;
      @*/
    public /*@ spec_pure @*/ UserEntity findByEmail(String email) {
        /*@ nullable @*/ UserEntity user = findByEmailOrNull(email);
        if (user == null) {
            throw new EntityNotFoundException("Usuário não encontrado com email='" + email + "'");
        }
        return user;
    }

    /** Busca por nome ou e-mail (todas as palavras da busca precisam aparecer). */
    /*@ public normal_behavior
      @   requires users.size() >= 0;
      @   requires (\forall int i; 0 <= i && i < users.size(); users.get(i) != null);
      @   requires searchQuery == null || Search.isBlank(searchQuery);
      @   assignable \nothing;
      @   ensures \fresh(\result);
      @   ensures \result.size() == users.size();
      @   ensures (\forall int i; 0 <= i && i < users.size(); \result.get(i) == users.get(i));
      @ also public behavior
      @   requires users.size() >= 0;
      @   requires (\forall int i; 0 <= i && i < users.size(); users.get(i) != null);
      @   requires searchQuery != null && !Search.isBlank(searchQuery);
      @   assignable \nothing;
      @   ensures \fresh(\result);
      @   ensures \result.size() <= users.size();
      @   ensures (\forall int k; 0 <= k && k < \result.size();
      @               (\exists int j; 0 <= j && j < users.size(); \result.values[k] == users.values[j]));
      @*/
    public List<UserEntity> findAll(/*@ nullable @*/ String searchQuery) {
        // Calculado antes do laço: depois do primeiro result.add o ESC não liga o isBlank da chamada ao requires.
        boolean matchAll = searchQuery == null || Search.isBlank(searchQuery);
        List<UserEntity> result = new ArrayList<>();
        //@ maintaining 0 <= i && i <= users.size();
        //@ maintaining result.size() <= i;
        //@ maintaining matchAll ==> result.size() == i;
        //@ maintaining matchAll ==> (\forall int k; 0 <= k && k < i; result.values[k] == users.values[k]);
        //@ maintaining (\forall int k; 0 <= k && k < result.size();
        //@                 (\exists int j; 0 <= j && j < i; result.values[k] == users.values[j]));
        //@ loop_assigns i, result.values;
        //@ decreasing users.size() - i;
        for (int i = 0; i < users.size(); i++) {
            UserEntity user = users.get(i);
            String text = user.getName() + " " + user.getEmail();
            if (matchAll || Search.matchesAllTokens(text, searchQuery)) {
                result.add(user);
            }
        }
        return result;
    }

    /*@ public normal_behavior
      @   requires users.size() >= 0;
      @   requires (\forall int i; 0 <= i && i < users.size(); users.get(i) != null);
      @   assignable \nothing;
      @   ensures \fresh(\result);
      @   ensures \result.size() <= users.size();
      @   ensures (\forall int k; 0 <= k && k < \result.size(); \result.get(k).role == role);
      @   ensures (\forall int k; 0 <= k && k < \result.size();
      @               (\exists int j; 0 <= j && j < users.size(); \result.values[k] == users.values[j]));
      @   ensures (\forall int j; 0 <= j && j < users.size();
      @               users.get(j).role == role ==> \result.values.contains(users.values[j]));
      @*/
    public List<UserEntity> findAllByRole(Role role) {
        List<UserEntity> result = new ArrayList<>();
        //@ maintaining 0 <= i && i <= users.size();
        //@ maintaining result.size() <= i;
        //@ maintaining (\forall int k; 0 <= k && k < result.size(); result.values[k].role == role);
        //@ maintaining (\forall int k; 0 <= k && k < result.size();
        //@                 (\exists int j; 0 <= j && j < i; result.values[k] == users.values[j]));
        //@ maintaining (\forall int j; 0 <= j && j < i;
        //@                 users.values[j].role == role ==> result.values.contains(users.values[j]));
        //@ loop_assigns i, result.values;
        //@ decreasing users.size() - i;
        for (int i = 0; i < users.size(); i++) {
            UserEntity user = users.get(i);
            if (user.getRole() == role) {
                result.add(user);
            }
        }
        return result;
    }

    /*@ public exceptional_behavior
      @   requires newPassword == null || !newPassword.equals(confirmPassword);
      @   assignable \nothing;
      @   signals_only PasswordInvalidException;
      @ also public exceptional_behavior
      @   requires newPassword != null && newPassword.equals(confirmPassword);
      @   requires newPassword.length() < MIN_PASSWORD_LENGTH;
      @   assignable \nothing;
      @   signals_only PasswordInvalidException;
      @ also public exceptional_behavior
      @   requires newPassword != null && newPassword.equals(confirmPassword)
      @            && newPassword.length() >= MIN_PASSWORD_LENGTH;
      @   requires (\forall int i; 0 <= i && i < users.size(); users.get(i) != null);
      @   requires (\forall int i; 0 <= i && i < users.size(); users.get(i).id != id);
      @   assignable \nothing;
      @   signals_only EntityNotFoundException;
      @ also public exceptional_behavior
      @   requires newPassword != null && newPassword.equals(confirmPassword)
      @            && newPassword.length() >= MIN_PASSWORD_LENGTH;
      @   requires (\forall int i; 0 <= i && i < users.size(); users.get(i) != null);
      @   requires (\exists int i; 0 <= i && i < users.size(); users.get(i).id == id);
      @   old UserEntity target = findById(id);
      @   requires !target.passwordHash.equals(hash(currentPassword));
      @   assignable \nothing;
      @   signals_only PasswordInvalidException;
      @ also public normal_behavior
      @   requires newPassword != null && newPassword.equals(confirmPassword)
      @            && newPassword.length() >= MIN_PASSWORD_LENGTH;
      @   requires (\forall int i; 0 <= i && i < users.size(); users.get(i) != null);
      @   requires (\exists int i; 0 <= i && i < users.size(); users.get(i).id == id);
      @   old UserEntity target = findById(id);
      @   requires target.passwordHash.equals(hash(currentPassword));
      @   assignable target.passwordHash;
      @   ensures target.passwordHash.equals(\old(hash(newPassword)));
      @*/
    public void updatePassword(String currentPassword, /*@ nullable @*/ String newPassword,
                               /*@ nullable @*/ String confirmPassword, long id) {
        validateNewPassword(newPassword, confirmPassword);

        UserEntity user = findById(id);

        requireCurrentPassword(user, currentPassword);

        user.setPasswordHash(hash(newPassword));
    }

    /*@ public exceptional_behavior
      @   requires (\forall int i; 0 <= i && i < users.size(); users.get(i) != null);
      @   requires (\forall int i; 0 <= i && i < users.size(); users.get(i).id != id);
      @   assignable \nothing;
      @   signals_only EntityNotFoundException;
      @ also public exceptional_behavior
      @   requires (\forall int i; 0 <= i && i < users.size(); users.get(i) != null);
      @   requires (\exists int i; 0 <= i && i < users.size(); users.get(i).id == id);
      @   old UserEntity target = findById(id);
      @   requires !target.active;
      @   assignable \nothing;
      @   signals_only EntityNotFoundException;
      @ also public normal_behavior
      @   requires (\forall int i; 0 <= i && i < users.size(); users.get(i) != null);
      @   requires (\exists int i; 0 <= i && i < users.size(); users.get(i).id == id);
      @   old UserEntity target = findById(id);
      @   requires target.active;
      @   assignable target.active;
      @   ensures !target.active;
      @*/
    public void disableUser(long id) {
        UserEntity user = findById(id);
        if (!user.isActive()) {
            throw new EntityNotFoundException("O usuário já está desativado.");
        }
        user.setActive(false);
    }

    /*@ public exceptional_behavior
      @   requires (\forall int i; 0 <= i && i < users.size(); users.get(i) != null);
      @   requires (\forall int i; 0 <= i && i < users.size(); users.get(i).id != id);
      @   assignable \nothing;
      @   signals_only EntityNotFoundException;
      @ also public exceptional_behavior
      @   requires (\forall int i; 0 <= i && i < users.size(); users.get(i) != null);
      @   requires (\exists int i; 0 <= i && i < users.size(); users.get(i).id == id);
      @   old UserEntity target = findById(id);
      @   requires target.active;
      @   assignable \nothing;
      @   signals_only EntityNotFoundException;
      @ also public normal_behavior
      @   requires (\forall int i; 0 <= i && i < users.size(); users.get(i) != null);
      @   requires (\exists int i; 0 <= i && i < users.size(); users.get(i).id == id);
      @   old UserEntity target = findById(id);
      @   requires !target.active;
      @   assignable target.active;
      @   ensures target.active;
      @*/
    public void activateUser(long id) {
        UserEntity user = findById(id);
        if (user.isActive()) {
            throw new EntityNotFoundException("O usuário já está ativo.");
        }
        user.setActive(true);
    }

    /*@ public exceptional_behavior
      @   requires (\forall int i; 0 <= i && i < users.size(); users.get(i) != null);
      @   requires (\forall int i; 0 <= i && i < users.size(); !users.get(i).email.equals(email));
      @   assignable \nothing;
      @   signals_only EntityNotFoundException;
      @ also public normal_behavior
      @   requires (\forall int i; 0 <= i && i < users.size(); users.get(i) != null);
      @   requires (\exists int i; 0 <= i && i < users.size(); users.get(i).email.equals(email));
      @   old UserEntity target = findByEmail(email);
      @   assignable target.role;
      @   ensures target.role == role;
      @*/
    public void updateRole(String email, Role role) {
        findByEmail(email).setRole(role);
    }

    /*@ public exceptional_behavior
      @   requires name == null || Search.isBlank(name);
      @   assignable \nothing;
      @   signals_only OperationErrorException;
      @ also public normal_behavior
      @   requires name != null && !Search.isBlank(name);
      @   assignable user.name;
      @   ensures user.name == name;
      @*/
    public void updateUserName(UserEntity user, /*@ nullable @*/ String name) {
        if (name == null || Search.isBlank(name)) {
            throw new OperationErrorException("Nome não pode ser vazio.");
        }
        user.setName(name);
    }

    //@ public normal_behavior
    //@   ensures \result == users.size();
    public /*@ pure @*/ int count() {
        return users.size();
    }

    /*@ private normal_behavior
      @   requires (\forall int i; 0 <= i && i < users.size(); users.get(i) != null);
      @   ensures \result == null ==> (\forall int i; 0 <= i && i < users.size(); !users.get(i).email.equals(email));
      @   ensures \result != null ==> users.contains(\result) && \result.email.equals(email);
      @   ensures \result != null ==> (\exists int i; 0 <= i && i < users.size(); users.get(i) == \result
      @                                 && (\forall int k; 0 <= k && k < i; !users.get(k).email.equals(email)));
      @*/
    private /*@ spec_public spec_pure nullable @*/ UserEntity findByEmailOrNull(String email) {
        //@ maintaining 0 <= i;
        //@ maintaining (\forall int k; 0 <= k && k < i; !users.get(k).email.equals(email));
        //@ decreasing users.size() - i;
        for (int i = 0; i < users.size(); i++) {
            UserEntity user = users.get(i);
            if (user.getEmail().equals(email)) {
                return user;
            }
        }
        return null;
    }

    /*@ private normal_behavior
      @   requires (\forall int i; 0 <= i && i < users.size(); users.get(i) != null);
      @   ensures \result == null ==> (\forall int i; 0 <= i && i < users.size(); users.get(i).id != id);
      @   ensures \result != null ==> users.contains(\result) && \result.id == id;
      @   ensures \result != null ==> (\exists int i; 0 <= i && i < users.size(); users.get(i) == \result
      @                                 && (\forall int k; 0 <= k && k < i; users.get(k).id != id));
      @*/
    private /*@ pure nullable @*/ UserEntity findByIdOrNull(long id) {
        //@ maintaining 0 <= i;
        //@ maintaining (\forall int k; 0 <= k && k < i; users.get(k).id != id);
        //@ decreasing users.size() - i;
        for (int i = 0; i < users.size(); i++) {
            UserEntity user = users.get(i);
            if (user.getId() == id) {
                return user;
            }
        }
        return null;
    }

    // O throw fica num método separado: lançado direto, o ESC esquece o conteúdo de users no caminho que continua.
    // Long.toString explícito: a conversão implícita de long na concatenação não tem especificação no OpenJML.
    /*@ private normal_behavior
      @   requires user != null;
      @   assignable \nothing;
      @ also private exceptional_behavior
      @   requires user == null;
      @   assignable \nothing;
      @   signals_only EntityNotFoundException;
      @*/
    private static void requireFound(/*@ nullable @*/ UserEntity user, long id) {
        if (user == null) {
            throw new EntityNotFoundException("Usuário não encontrado com id='" + Long.toString(id) + "'");
        }
    }

    // Os throws de save ficam em métodos separados: lançados direto, o ESC esquece o conteúdo de users.
    // Pattern.matches no lugar de String.matches (mesmo resultado): só o primeiro tem especificação em specs/.
    // Integer.toString explícito: a conversão implícita de int na concatenação não tem especificação no OpenJML.
    /*@ private exceptional_behavior
      @   requires name == null || Search.isBlank(name);
      @   assignable \nothing;
      @   signals_only OperationErrorException;
      @ also private exceptional_behavior
      @   requires name != null && !Search.isBlank(name);
      @   requires email == null || !Pattern.matches(EMAIL_REGEX, email);
      @   assignable \nothing;
      @   signals_only OperationErrorException;
      @ also private exceptional_behavior
      @   requires name != null && !Search.isBlank(name) && email != null && Pattern.matches(EMAIL_REGEX, email);
      @   requires password == null || password.length() < MIN_PASSWORD_LENGTH;
      @   assignable \nothing;
      @   signals_only PasswordInvalidException;
      @ also private normal_behavior
      @   requires name != null && !Search.isBlank(name) && email != null && Pattern.matches(EMAIL_REGEX, email)
      @            && password != null && password.length() >= MIN_PASSWORD_LENGTH;
      @   assignable \nothing;
      @*/
    private static void validateNewUser(/*@ nullable @*/ String name, /*@ nullable @*/ String email,
                                        /*@ nullable @*/ String password) {
        if (name == null || Search.isBlank(name)) {
            throw new OperationErrorException("Nome não pode ser vazio.");
        }
        if (email == null || !Pattern.matches(EMAIL_REGEX, email)) {
            throw new OperationErrorException("Formato do e-mail inválido (use @gmail.com).");
        }
        if (password == null || password.length() < MIN_PASSWORD_LENGTH) {
            throw new PasswordInvalidException(
                    "Senha deve ter ao menos " + Integer.toString(MIN_PASSWORD_LENGTH) + " caracteres.");
        }
    }

    /*@ private normal_behavior
      @   requires existing == null;
      @   assignable \nothing;
      @ also private exceptional_behavior
      @   requires existing != null;
      @   assignable \nothing;
      @   signals_only OperationErrorException;
      @*/
    private static void requireNewEmail(/*@ nullable @*/ UserEntity existing, String email) {
        if (existing != null) {
            throw new OperationErrorException("Já existe um usuário com o e-mail " + email);
        }
    }

    // Os throws de updatePassword ficam em métodos separados: lançados direto, o ESC esquece o conteúdo de users e
    // deixa de ligar o hash do contrato à chamada no código.
    // Integer.toString explícito: a conversão implícita de int na concatenação não tem especificação no OpenJML.
    /*@ private exceptional_behavior
      @   requires newPassword == null || !newPassword.equals(confirmPassword);
      @   assignable \nothing;
      @   signals_only PasswordInvalidException;
      @ also private exceptional_behavior
      @   requires newPassword != null && newPassword.equals(confirmPassword);
      @   requires newPassword.length() < MIN_PASSWORD_LENGTH;
      @   assignable \nothing;
      @   signals_only PasswordInvalidException;
      @ also private normal_behavior
      @   requires newPassword != null && newPassword.equals(confirmPassword)
      @            && newPassword.length() >= MIN_PASSWORD_LENGTH;
      @   assignable \nothing;
      @*/
    private static void validateNewPassword(/*@ nullable @*/ String newPassword,
                                            /*@ nullable @*/ String confirmPassword) {
        if (newPassword == null || !newPassword.equals(confirmPassword)) {
            throw new PasswordInvalidException("Nova senha não é igual a confirma senha");
        }
        if (newPassword.length() < MIN_PASSWORD_LENGTH) {
            throw new PasswordInvalidException(
                    "Senha deve ter ao menos " + Integer.toString(MIN_PASSWORD_LENGTH) + " caracteres.");
        }
    }

    /*@ private normal_behavior
      @   requires user.passwordHash.equals(hash(currentPassword));
      @   assignable \nothing;
      @ also private exceptional_behavior
      @   requires !user.passwordHash.equals(hash(currentPassword));
      @   assignable \nothing;
      @   signals_only PasswordInvalidException;
      @*/
    private static void requireCurrentPassword(UserEntity user, String currentPassword) {
        if (!user.getPasswordHash().equals(hash(currentPassword))) {
            throw new PasswordInvalidException("Senha atual é inválida");
        }
    }

    // Os throws de authenticate ficam num método separado: lançados direto, o ESC deixa de ligar o hash(password) do
    // contrato à chamada no código.
    /*@ private exceptional_behavior
      @   requires user == null;
      @   assignable \nothing;
      @   signals_only EntityNotFoundException;
      @ also private exceptional_behavior
      @   requires user != null && !user.active;
      @   assignable \nothing;
      @   signals_only UnauthorizedAccessException;
      @ also private normal_behavior
      @   requires user != null && user.active;
      @   assignable \nothing;
      @*/
    private static void requireActiveUser(/*@ nullable @*/ UserEntity user) {
        if (user == null) {
            throw new EntityNotFoundException("Usuário não encontrado.");
        }
        if (!user.isActive()) {
            throw new UnauthorizedAccessException("Usuário inativo");
        }
    }

    /*@ private normal_behavior
      @   ensures \result != null;
      @*/
    private static /*@ spec_public spec_pure @*/ String hash(String password) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(password.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
