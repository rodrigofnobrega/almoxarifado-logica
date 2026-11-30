package almoxarifado.service;

import almoxarifado.exception.EntityNotFoundException;
import almoxarifado.exception.ModifyStatusException;
import almoxarifado.exception.OperationErrorException;
import almoxarifado.exception.UnauthorizedAccessException;
import almoxarifado.model.AssetEntity;
import almoxarifado.model.AssetStatusEnum;
import almoxarifado.model.LoanEntity;
import almoxarifado.model.UserEntity;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Bens patrimoniais e seus empréstimos. Datas entram por parâmetro (today) para as regras serem funções puras.
 * Invariante: cada bem tem no máximo um empréstimo ativo, e é o currentLoan dele.
 */
public class LoanService {
    public static final int MAX_LOAN_DAYS = 30;

    private final List<AssetEntity> assets = new ArrayList<>();
    private final List<LoanEntity> loans = new ArrayList<>();
    private long nextAssetId = 1;
    private long nextLoanId = 1;

    public AssetEntity registerAsset(String name, long tag) {
        if (name == null || name.isBlank()) {
            throw new OperationErrorException("Nome do bem não pode ser vazio.");
        }
        if (tag < 0) {
            throw new OperationErrorException("Tombamento não pode ser negativo.");
        }
        for (AssetEntity asset : assets) {
            if (asset.getTag() == tag) {
                throw new OperationErrorException("Já existe um bem com o tombamento " + tag);
            }
        }
        AssetEntity asset = new AssetEntity(nextAssetId++, tag, name);
        assets.add(asset);
        return asset;
    }

    public List<AssetEntity> findAllAssets(String searchQuery) {
        List<AssetEntity> result = new ArrayList<>();
        for (AssetEntity asset : assets) {
            if (Search.matchesAllTokens(asset.getName(), searchQuery)) {
                result.add(asset);
            }
        }
        return result;
    }

    public AssetEntity findAssetById(long id) {
        for (AssetEntity asset : assets) {
            if (asset.getId() == id) {
                return asset;
            }
        }
        throw new EntityNotFoundException("Bem não encontrado com id=" + id);
    }

    /** Empresta por days dias (1..MAX_LOAN_DAYS). Usuário inativo ou com atraso não pode pegar emprestado. */
    public LoanEntity lend(long assetId, UserEntity user, int days, LocalDate today, UserEntity admin) {
        AssetEntity asset = findAssetById(assetId);
        if (!user.isActive()) {
            throw new UnauthorizedAccessException("Usuário inativo");
        }
        if (days < 1 || days > MAX_LOAN_DAYS) {
            throw new OperationErrorException("Prazo deve ser de 1 a " + MAX_LOAN_DAYS + " dias.");
        }
        if (hasOverdueLoan(user, today)) {
            throw new UnauthorizedAccessException("Usuário possui empréstimo em atraso.");
        }

        LoanEntity loan = new LoanEntity(nextLoanId, asset, user, admin, today, today.plusDays(days));
        asset.lend(loan);
        nextLoanId++;
        loans.add(loan);
        return loan;
    }

    /** @return o empréstimo encerrado (wasReturnedLate() indica atraso). */
    public LoanEntity giveBack(long assetId, LocalDate today) {
        AssetEntity asset = findAssetById(assetId);
        LoanEntity loan = asset.getCurrentLoan();
        if (loan == null) {
            throw new ModifyStatusException("Bem não está emprestado.");
        }
        if (today.isBefore(loan.getLentAt())) {
            throw new OperationErrorException("Data de devolução anterior à data do empréstimo.");
        }
        asset.giveBack();
        loan.setReturnedAt(today);
        return loan;
    }

    public void changeAssetStatus(long assetId, AssetStatusEnum status) {
        findAssetById(assetId).changeStatus(status);
    }

    public boolean hasOverdueLoan(UserEntity user, LocalDate today) {
        for (LoanEntity loan : loans) {
            if (loan.getUser().getId() == user.getId() && loan.isOverdue(today)) {
                return true;
            }
        }
        return false;
    }

    public List<LoanEntity> findOverdue(LocalDate today) {
        List<LoanEntity> result = new ArrayList<>();
        for (LoanEntity loan : loans) {
            if (loan.isOverdue(today)) {
                result.add(loan);
            }
        }
        return result;
    }

    public List<LoanEntity> findByUser(UserEntity user) {
        List<LoanEntity> result = new ArrayList<>();
        for (LoanEntity loan : loans) {
            if (loan.getUser().getId() == user.getId()) {
                result.add(loan);
            }
        }
        return result;
    }
}
