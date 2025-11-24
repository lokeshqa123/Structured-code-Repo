package PDFautomation.pdfdownload;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.openqa.selenium.By;
import org.openqa.selenium.OutputType;
import org.openqa.selenium.TakesScreenshot;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.chrome.ChromeDriver;
import org.openqa.selenium.chrome.ChromeOptions;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.WebDriverWait;

import io.github.bonigarcia.wdm.WebDriverManager;
import PDFautomation.pdfdownload.util.ExcelUtils;
import PDFautomation.pdfdownload.util.WebDriverUtils;
import PDFautomation.pdfdownload.pages.AdvancedSearchPage;
import PDFautomation.pdfdownload.pages.CarePlanPage;

public class PDFautomation {

    private static final String BASE_URL = "https://ippne.truchart.com/truchart_app/Home.jsp";
    private static final String USERNAME = "CDWadmin1";
    private static final String PASSWORD = "CDWadmin1";
    private static final String DEFAULT_EXCEL = "downloads/CDW - Care Plan Work.xlsx";

    public static void main(String[] args) throws Exception {
        String excelPath = args.length > 0 ? args[0] : DEFAULT_EXCEL;
        Path downloadsDir = Paths.get(System.getProperty("user.home"), "Downloads");

        WebDriverManager.chromedriver().setup();

        ChromeOptions options = new ChromeOptions();
        Map<String, Object> prefs = new HashMap<>();
        prefs.put("plugins.always_open_pdf_externally", true);
        prefs.put("download.prompt_for_download", false);
        prefs.put("download.default_directory", downloadsDir.toString());
        options.setExperimentalOption("prefs", prefs);

        WebDriver driver = new ChromeDriver(options);
        WebDriverWait wait = new WebDriverWait(driver, Duration.ofSeconds(30));
        driver.manage().window().maximize();

        // ====== ADDED: declare accountNumber here so it is in scope for the whole method ======
        String accountNumber = null;

        try {
            System.out.println("Started (Excel: " + excelPath + ")");
            driver.get(BASE_URL);

            wait.until(ExpectedConditions.visibilityOfElementLocated(By.id("tru_username"))).sendKeys(USERNAME);
            driver.findElement(By.id("j_password")).sendKeys(PASSWORD);
            wait.until(ExpectedConditions.elementToBeClickable(
                    By.xpath("//form[@name='login']//button[.//span[normalize-space()='Login']]")
            )).click();

            // Save the root window handle to return to it after each iteration
            final String rootWindow = driver.getWindowHandle();

            // -------------------------
            // Open Advanced Participant Search modal (magnifier -> advanced)
            // -------------------------

            // ==== TEST SCREENSHOT AFTER LOGIN ====
try {
    // Make sure the folder exists (will create if missing)
    Files.createDirectories(Path.of("C:/screenshots"));

    String filename = "login_test_" + System.currentTimeMillis() + ".png";

    File src = ((TakesScreenshot) driver).getScreenshotAs(OutputType.FILE);
    Files.copy(src.toPath(), Path.of("C:/screenshots", filename));

    System.out.println("Screenshot saved at: C:/screenshots/" + filename);
} catch (Exception e) {
    e.printStackTrace();
    System.out.println("Screenshot capture FAILED.");
}
// ==== END TEST SCREENSHOT ====

            // Read all account numbers from Excel column B (starting from B2)
            List<String> accountNumbers = ExcelUtils.readAccountNumbers(excelPath, "IPO", /*startRowIndex=*/1, /*colIndex B=*/1, /*maxCount=*/10000);
            if (accountNumbers.isEmpty()) {
                throw new RuntimeException("No account numbers found in Excel (column B starting from row 2).");
            }
            System.out.println("Total accounts to process: " + accountNumbers.size());

            // ====== ADDED: iterate each account and run the same flow via a dedicated method ======
            int idx = 0;
            for (String acct : accountNumbers) {
                idx++;
                accountNumber = acct;
                System.out.println("========== Processing " + idx + "/" + accountNumbers.size() + " | Account: " + accountNumber + " ==========");
                processAccount(driver, wait, downloadsDir, accountNumber, rootWindow);
            }

            System.out.println("All accounts processed.");

        } finally {
            driver.quit();
        }
    }

    private static void processAccount(WebDriver driver, WebDriverWait wait, Path downloadsDir, String accountNumber, String rootWindow) throws Exception {
        try { driver.switchTo().window(rootWindow); driver.switchTo().defaultContent(); } catch (Exception ignore) {}
        WebDriverUtils.closeAnyOpenDialog(driver);

        AdvancedSearchPage searchPage = new AdvancedSearchPage(driver, wait);
        searchPage.openAdvancedSearch();
        System.out.println("Advanced Search modal opened successfully");
        searchPage.searchAccountAndOpenFirstResult(accountNumber);
        System.out.println("Clicked first search result row and returned to default content.");

        CarePlanPage carePlan = new CarePlanPage(driver, wait);
        Path downloaded = carePlan.generateIdtPdfAndDownload(downloadsDir);

        Path renamed = downloadsDir.resolve(accountNumber + ".pdf");
        if (Files.exists(renamed)) {
            renamed = downloadsDir.resolve(accountNumber + "_" + System.currentTimeMillis() + ".pdf");
        }
        Files.move(downloaded, renamed);
        System.out.println("Downloaded: " + downloaded);
        System.out.println("Renamed: " + renamed);
        System.out.println("Done for account: " + accountNumber);

        WebDriverUtils.closeAnyOpenDialog(driver);
        try { Thread.sleep(200); } catch (InterruptedException ie) { Thread.currentThread().interrupt(); }
        WebDriverUtils.closeAllBut(driver, rootWindow);
        try { driver.switchTo().window(rootWindow); driver.switchTo().defaultContent(); } catch (Exception ignore) {}
    }
}