package PDFautomation.pdfdownload.pages;

import java.time.Duration;
import java.util.List;

import org.openqa.selenium.By;
import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.StaleElementReferenceException;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.Select;
import org.openqa.selenium.support.ui.WebDriverWait;

import PDFautomation.pdfdownload.util.WebDriverUtils;

public class AdvancedSearchPage {

    private final WebDriver driver;
    private final WebDriverWait wait;

    private static final By BTN_SEARCH = By.id("single-search");
    private static final By BTN_ADVANCED = By.xpath("//button[@title='Advanced Participant Search']");

    private static final By MEMBERSHIP_SELECT = By.xpath("//form[@name='form_patientSearch']//select[@name='membershipstate']");
    private static final By ACCOUNT_FIELD = By.xpath("//form[@name='form_patientSearch']//input[@name='accountnumber']");
    private static final By BTN_FIND = By.xpath("//button[normalize-space()='Find' or normalize-space()='Search'] | //button[@id='FindButton']");

    private static final By RESULTS_ROWS = By.cssSelector(
        "table#patientSearchTablesorter tbody tr.patient-result-row, " +
        "table.tablesorter tbody tr.patient-result-row, " +
        "table.tablesorter tbody tr");

    public AdvancedSearchPage(WebDriver driver, WebDriverWait wait) {
        this.driver = driver;
        this.wait = wait;
    }

    public void openAdvancedSearch() {
        WebDriverUtils.safeJsClick(driver, wait, BTN_SEARCH);
        WebElement adv = wait.until(ExpectedConditions.presenceOfElementLocated(BTN_ADVANCED));
        ((JavascriptExecutor) driver).executeScript("arguments[0].click();", adv);
        wait.until(ExpectedConditions.visibilityOfElementLocated(By.cssSelector("div.ui-dialog[role='dialog']")));
    }

    public void searchAccountAndOpenFirstResult(String accountNumber) {
        // ensure in the iframe of dialog
        boolean inFrame = WebDriverUtils.switchToFirstFrameInDialog(driver, wait);
        if (!inFrame) {
            throw new RuntimeException("Advanced Search iframe not found");
        }
        // membership = All
        WebElement selectEl = wait.until(ExpectedConditions.presenceOfElementLocated(MEMBERSHIP_SELECT));
        try {
            new Select(selectEl).selectByVisibleText("All");
        } catch (Exception e) {
            ((JavascriptExecutor) driver).executeScript("arguments[0].value = arguments[1]; arguments[0].dispatchEvent(new Event('change', { bubbles: true }));", selectEl, "All");
        }
        // account field
        WebElement acct = wait.until(ExpectedConditions.presenceOfElementLocated(ACCOUNT_FIELD));
        acct.clear();
        acct.sendKeys(accountNumber);
        // find
        wait.until(ExpectedConditions.elementToBeClickable(BTN_FIND)).click();

        // Wait and stale-safe click on first row
        WebDriverWait shortWait = new WebDriverWait(driver, Duration.ofSeconds(10));
        int attempts = 0;
        while (true) {
            try {
                List<WebElement> rows = shortWait.until(ExpectedConditions.numberOfElementsToBeMoreThan(RESULTS_ROWS, 0));
                WebElement first = rows.get(0);
                ((JavascriptExecutor) driver).executeScript("arguments[0].scrollIntoView(true);", first);
                ((JavascriptExecutor) driver).executeScript("arguments[0].click();", first);
                break;
            } catch (StaleElementReferenceException e) {
                if (++attempts > 3) throw e;
            }
        }

        // back to default for next steps
        driver.switchTo().defaultContent();
    }
}
