package almoxarifado.model;

import almoxarifado.exception.ModifyStatusException;

/**
 * Bem patrimonial: uma unidade identificada por número de tombamento, emprestada e devolvida (não consumida).
 * Invariante: status == EMPRESTADO <=> currentLoan != null. BAIXADO é final.
 */
public class AssetEntity {
    private final long id;
    private final long tag;
    private final String name;
    private AssetStatusEnum status = AssetStatusEnum.DISPONIVEL;
    private LoanEntity currentLoan;

    public AssetEntity(long id, long tag, String name) {
        this.id = id;
        this.tag = tag;
        this.name = name;
    }

    public long getId() { return id; }

    public long getTag() { return tag; }

    public String getName() { return name; }

    public AssetStatusEnum getStatus() { return status; }

    public LoanEntity getCurrentLoan() { return currentLoan; }

    public void lend(LoanEntity loan) {
        if (status != AssetStatusEnum.DISPONIVEL) {
            throw new ModifyStatusException("Bem não está disponível para empréstimo (status " + status + ").");
        }
        status = AssetStatusEnum.EMPRESTADO;
        currentLoan = loan;
    }

    public void giveBack() {
        if (status != AssetStatusEnum.EMPRESTADO) {
            throw new ModifyStatusException("Bem não está emprestado.");
        }
        status = AssetStatusEnum.DISPONIVEL;
        currentLoan = null;
    }

    /** Transições manuais. EMPRESTADO só entra e sai por lend/giveBack. */
    public void changeStatus(AssetStatusEnum to) {
        if (!canChange(status, to)) {
            throw new ModifyStatusException("Não é possível passar o bem de " + status + " para " + to + ".");
        }
        status = to;
    }

    /** DISPONIVEL <-> EM_MANUTENCAO; DISPONIVEL ou EM_MANUTENCAO -> BAIXADO. */
    public static boolean canChange(AssetStatusEnum from, AssetStatusEnum to) {
        return (from == AssetStatusEnum.DISPONIVEL && (to == AssetStatusEnum.EM_MANUTENCAO || to == AssetStatusEnum.BAIXADO))
                || (from == AssetStatusEnum.EM_MANUTENCAO && (to == AssetStatusEnum.DISPONIVEL || to == AssetStatusEnum.BAIXADO));
    }

    @Override
    public String toString() {
        return "#" + id + " " + name + " [tombamento " + tag + "] " + status
                + (currentLoan != null ? " com " + currentLoan.getUser().getEmail() + " até " + currentLoan.getDueDate() : "");
    }
}
