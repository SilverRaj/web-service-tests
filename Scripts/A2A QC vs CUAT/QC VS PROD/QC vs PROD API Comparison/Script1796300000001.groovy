import static com.kms.katalon.core.testcase.TestCaseFactory.findTestCase
import static com.kms.katalon.core.testdata.TestDataFactory.findTestData

import com.kms.katalon.core.configuration.RunConfiguration
import com.kms.katalon.core.model.FailureHandling as FailureHandling
import com.kms.katalon.core.testobject.ConditionType as ConditionType
import com.kms.katalon.core.testobject.RestRequestObjectBuilder as RestRequestObjectBuilder
import com.kms.katalon.core.testobject.TestObjectProperty as TestObjectProperty
import com.kms.katalon.core.util.KeywordUtil as KeywordUtil
import com.kms.katalon.core.webservice.keyword.WSBuiltInKeywords as WS
import com.kms.katalon.core.webui.keyword.WebUiBuiltInKeywords as WebUI
import groovy.json.JsonOutput
import groovy.json.JsonSlurper
import internal.GlobalVariable as GlobalVariable

/*
 * QC vs Production API comparison, driven by Excel.
 *
 * Run with Profiles > API Test selected (needs casUsername/casPassword/casHostUrl for QC and Production).
 *
 * Excel : Data Files/APIComparison.xlsx  (Test Data: APIComparison), sheet Sheet1, one row per API request.
 *
 *   TC_ID        required  unique id, used in logs and file names
 *   Run          optional  N / No / False skips the row. Empty or anything else runs it.
 *   Description  optional  free text
 *   Body         required  the HTTP body (JSON).
 *   QC_URL       optional  overrides the default QC URL for this row
 *   PROD_URL     optional  overrides the default Production URL for this row
 *   any other column       a value that can be fed into the body
 *
 * Feeding values in from Excel. Add a column named exactly like the JSON field (case, spaces and
 * underscores are ignored, so "clientId", "Client Id" and "client_id" all match). Two ways to use it:
 *
 *   1. Automatic. If the body has a top-level field with the same name as a column and the cell is
 *      not empty, the cell value replaces the value in the body. Empty cell = the body value is kept.
 *        columns: clientId, clientName, dataView, fieldType, max, phiRuleId, fiRuleId, phiCSDate, ...
 *      The original type is kept: "max": "50000" stays text, "pageSize": 100 stays a number,
 *      a list field such as "eligibilityType": [..] takes a comma separated cell (medical,vision).
 *
 *   2. Placeholder. For any field, at any depth:
 *        "comparisonFrom": "{{DATE}}"            uses the column named comparisonFrom (the field name)
 *        "comparisonFrom": "{{comparisonFrom}}"  uses the column named inside the braces
 *      {{DATE}} is only a marker. With a placeholder the cell must not be empty.
 *
 * When clientName comes from Excel, the clientName in the default QC and Production URLs follows it.
 * (The login token belongs to one client, so another client needs matching access.)
 * No script change is needed to add a new field.
 *
 * For every row: the same body is sent to QC and to PROD, the two response bodies are kept in
 * variables, compared, and the row passes only when both return 200 and the bodies match.
 * Responses are also saved to <project>/responses/QC_vs_PROD/QC_<TC_ID>.json and PROD_<TC_ID>.json.
 */

final String TEST_DATA = 'APIComparison'
final String DEFAULT_QC_URL = 'https://dasqc.int.cgt.us/das?clientName=crdemo&ticket=random'
final String DEFAULT_PROD_URL = 'https://das.int.cgt.us/das?clientName=crdemo&ticket=random'

// Excel columns that are not placeholder values.
final Set<String> RESERVED_COLUMNS = ['TC_ID', 'Run', 'Description', 'Body', 'QC_URL', 'PROD_URL', 'CUAT_URL'] as Set

// Keys that are expected to differ between environments (timing values, timestamps, request ids).
// They are skipped at every level of the response. Add more key names here as needed.
final Set<String> IGNORE_FIELDS = ['queryTime', 'renderingTime'] as Set

// Stop early if this many rows in a row get no response at all (VPN down, host unreachable).
final int MAX_CONSECUTIVE_NETWORK_FAILURES = 3

// 1. Bearer tokens. Each token test case reuses an existing valid token.
WebUI.callTestCase(findTestCase('Test Cases/A2A QC vs CUAT/QC/tokenGeneration'), [:], FailureHandling.STOP_ON_FAILURE)
WebUI.callTestCase(findTestCase('Test Cases/A2A QC vs CUAT/PROD/tokenGeneration'), [:], FailureHandling.STOP_ON_FAILURE)

String tokenQC = GlobalVariable.bearerTokenQC?.toString()?.trim()
String tokenPROD = GlobalVariable.bearerTokenPROD?.toString()?.trim()
if (!tokenQC?.startsWith('eyJ')) {
    KeywordUtil.markFailedAndStop('bearerTokenQC is empty after tokenGeneration. Check casUsernameQC and casPasswordQC in Profiles > API Test.')
}
if (!tokenPROD?.startsWith('eyJ')) {
    KeywordUtil.markFailedAndStop('bearerTokenPROD is empty after tokenGeneration. Check casUsernamePROD and casPasswordPROD in Profiles > API Test.')
}

// 2. Read the Excel data.
def data = findTestData(TEST_DATA)
int rowCount = data.getRowNumbers()
if (rowCount == 0) {
    KeywordUtil.markFailedAndStop("No rows found in test data '$TEST_DATA' (Data Files/APIComparison.xlsx, Sheet1).")
}
List<String> placeholderColumns = (data.getColumnNames() as List<String>).findAll { !(it in RESERVED_COLUMNS) }
KeywordUtil.logInfo("Rows in Excel: $rowCount. Placeholder columns: $placeholderColumns")

File outDir = new File(RunConfiguration.getProjectDir(), 'responses/QC_vs_PROD')
outDir.mkdirs()

// Response content kept in variables: responsesQC[TC_ID] and responsesPROD[TC_ID] hold the response body text.
Map<String, String> responsesQC = [:]
Map<String, String> responsesPROD = [:]

List<String> failures = []
List<String> passed = []
List<String> skipped = []
int consecutiveNetworkFailures = 0

for (int row = 1; row <= rowCount; row++) {
    String tcId = cell(data, 'TC_ID', row)
    String rawBody = cell(data, 'Body', row)

    // Ignore completely empty rows.
    if ((tcId == null) && (rawBody == null)) {
        continue
    }
    tcId = tcId ?: "ROW_$row"

    String runFlag = cell(data, 'Run', row)
    if ((runFlag != null) && (runFlag.toLowerCase() in ['n', 'no', 'false', '0'])) {
        skipped << tcId
        KeywordUtil.logInfo("[$tcId] Skipped (Run = $runFlag)")
        continue
    }

    String safeId = tcId.replaceAll('[^A-Za-z0-9_.-]', '_')
    KeywordUtil.logInfo("[$tcId] ${cell(data, 'Description', row) ?: ''}")

    try {
        if (rawBody == null) {
            throw new IllegalArgumentException("Excel column 'Body' is empty in row $row")
        }

        // Fill {{DATE}} and {{column name}} from this row. See fillBody.
        String bodyJson = fillBody(rawBody, data, row, placeholderColumns)
        KeywordUtil.logInfo("[$tcId] Request body:\n$bodyJson")

        String urlQC = cell(data, 'QC_URL', row) ?: withClientName(DEFAULT_QC_URL, bodyJson)
        String urlPROD = cell(data, 'PROD_URL', row) ?: withClientName(DEFAULT_PROD_URL, bodyJson)

        // 3. Same body to both environments.
        def responseQC = sendWithRetry("[$tcId] QC", buildRequest(urlQC, tokenQC, bodyJson))
        def responsePROD = sendWithRetry("[$tcId] PROD", buildRequest(urlPROD, tokenPROD, bodyJson))
        consecutiveNetworkFailures = 0

        int statusQC = responseQC.getStatusCode()
        int statusPROD = responsePROD.getStatusCode()

        // 4. Store the response content in variables, print it and save it.
        String textQC = responseQC.getResponseText() ?: ''
        String textPROD = responsePROD.getResponseText() ?: ''
        responsesQC[tcId] = textQC
        responsesPROD[tcId] = textPROD

        printBody("$tcId QC", statusQC, textQC)
        printBody("$tcId PROD", statusPROD, textPROD)
        new File(outDir, "QC_${safeId}.json").setText(textQC, 'UTF-8')
        new File(outDir, "PROD_${safeId}.json").setText(textPROD, 'UTF-8')

        // 5. Compare.
        List<String> problems = []
        if (statusQC != 200) {
            problems << "QC returned status $statusQC. ${describeResponse(responseQC)}"
        }
        if (statusPROD != 200) {
            problems << "PROD returned status $statusPROD. ${describeResponse(responsePROD)}"
        }
        if ((statusQC == 200) && (statusPROD == 200)) {
            def jsonQC = parseJson(textQC)
            def jsonPROD = parseJson(textPROD)

            if ((jsonQC == null) || (jsonPROD == null)) {
                // Not JSON: compare the raw text.
                if (textQC.trim() != textPROD.trim()) {
                    problems << 'Response bodies are not JSON and the text differs'
                }
            } else {
                List<String> diffs = []
                diffJson(jsonQC, jsonPROD, '$', diffs, IGNORE_FIELDS)
                if (diffs) {
                    problems << "${diffs.size()} difference(s) between QC and Production:\n    " + diffs.take(50).join('\n    ') +
                        ((diffs.size() > 50) ? "\n    ... and ${diffs.size() - 50} more" : '')
                }
            }
        }

        if (problems) {
            throw new IllegalStateException(problems.join('\n  '))
        }
        passed << tcId
        KeywordUtil.markPassed("[$tcId] PASSED: QC and PROD response bodies match")
    } catch (Throwable t) {
        String message = "[$tcId] FAILED: ${t.getMessage()}"
        KeywordUtil.logInfo(message)
        failures << message

        if (t.getMessage()?.contains('no usable response')) {
            consecutiveNetworkFailures++
            if (consecutiveNetworkFailures >= MAX_CONSECUTIVE_NETWORK_FAILURES) {
                failures << "Stopped early: $consecutiveNetworkFailures rows in a row got no response. Check the VPN and that the QC and Production hosts are reachable. Remaining rows were not run."
                break
            }
        } else {
            consecutiveNetworkFailures = 0
        }
    }
}

// 6. Summary. Every row runs even if one fails; the test case is marked failed once at the end.
KeywordUtil.logInfo("SUMMARY: ${passed.size()} passed, ${failures.findAll { it.contains('FAILED') }.size()} failed, ${skipped.size()} skipped")
println("SUMMARY: ${passed.size()} passed, ${failures.findAll { it.contains('FAILED') }.size()} failed, ${skipped.size()} skipped")
if (failures) {
    KeywordUtil.markFailed("${failures.size()} problem(s):\n" + failures.join('\n'))
}

// ---------------------------------------------------------------------------------------------

// Returns the trimmed Excel cell, or null if the column is missing or the cell is empty.
String cell(def data, String column, int row) {
    try {
        String value = data.getValue(column, row)?.toString()?.trim()
        return (value && (value != 'null')) ? value : null
    } catch (Exception e) {
        return null
    }
}

/*
 * Replaces placeholders in the body.
 *   "comparisonFrom": "{{DATE}}"  -> the Excel column named comparisonFrom
 *   "comparisonFrom": "{{other}}" -> the Excel column named other, when that column exists
 * A {{DATE}} (or any marker that is not itself a column) always falls back to the JSON field name,
 * so new fields only need a new Excel column.
 */
String fillBody(String rawBody, def data, int row, List<String> columns) {
    def parsed = parseJson(rawBody)
    if (parsed == null) {
        throw new IllegalArgumentException('Body is not valid JSON. Write placeholders as strings, for example "comparisonFrom": "{{DATE}}".')
    }
    List<String> missing = []
    def filled = fillNode(parsed, null, data, row, columns, missing)

    // Top-level fields: a column with the same name replaces the value in the body (when the cell is not empty).
    if ((parsed instanceof Map) && (filled instanceof Map)) {
        new ArrayList(filled.keySet()).each { key ->
            def rawValue = parsed[key]
            boolean isPlaceholder = (rawValue instanceof String) && rawValue.contains('{{')
            String column = findColumn(key.toString(), columns)
            def current = filled[key]
            if ((column != null) && !isPlaceholder && isFeedable(current)) {
                String value = cell(data, column, row)
                if (value != null) {
                    try {
                        filled[key] = coerceCell(value, current)
                    } catch (Exception e) {
                        missing << "\"$key\": column '$column' value '$value' does not fit: ${e.getMessage()}"
                    }
                }
            }
        }
    }

    if (missing) {
        throw new IllegalArgumentException('Could not fill:\n    ' + missing.unique().join('\n    '))
    }
    return JsonOutput.prettyPrint(JsonOutput.toJson(filled))
}

// Fields that a single Excel cell can replace: a text, number or true/false value, or a list of those.
boolean isFeedable(def value) {
    if (value instanceof Map) {
        return false
    }
    if (value instanceof List) {
        return value.every { !(it instanceof Map) && !(it instanceof List) }
    }
    return true
}

// Converts the Excel cell text to the same type as the value it replaces.
def coerceCell(String cellValue, def original) {
    if (original instanceof Boolean) {
        return cellValue.toLowerCase() in ['true', 'y', 'yes', '1']
    }
    if (original instanceof Number) {
        BigDecimal number = new BigDecimal(cellValue)
        if ((original instanceof Integer) || (original instanceof Long) || (original instanceof BigInteger)) {
            return number.intValueExact()
        }
        return number
    }
    if (original instanceof List) {
        return cellValue.split(',').collect { it.trim() }.findAll { it }
    }
    return cellValue
}

// Makes the clientName in the URL follow the clientName that is in the request body.
String withClientName(String url, String bodyJson) {
    def json = parseJson(bodyJson)
    def name = (json instanceof Map) ? json.clientName : null
    if (!(name instanceof String) || !name) {
        return url
    }
    String encoded = java.net.URLEncoder.encode(name, 'UTF-8')
    return url.replaceFirst(/([?&])clientName=[^&]*/) { all, separator -> "${separator}clientName=${encoded}".toString() }
}

def fillNode(def node, String key, def data, int row, List<String> columns, List<String> missing) {
    if (node instanceof Map) {
        Map out = new LinkedHashMap()
        node.each { k, v ->
            out[k] = fillNode(v, k.toString(), data, row, columns, missing)
        }
        return out
    }
    if (node instanceof List) {
        return node.collect { fillNode(it, key, data, row, columns, missing) }
    }
    if (node instanceof String) {
        return fillString(node, key, data, row, columns, missing)
    }
    return node
}

String fillString(String text, String key, def data, int row, List<String> columns, List<String> missing) {
    // The whole value is one placeholder, for example "{{DATE}}" or "{{comparisonFrom}}".
    def whole = (text =~ /^\{\{\s*([^}]+?)\s*\}\}$/)
    if (whole.matches()) {
        String token = whole.group(1).trim()
        String column = resolveColumn(token, key, columns)
        if (column == null) {
            String lookedFor = (key == null) ? token : "$token or $key"
            missing << "\"$key\": \"{{$token}}\" needs an Excel column named $lookedFor"
            return text
        }
        String value = cell(data, column, row)
        if (value == null) {
            missing << "\"$key\": column '$column' is empty in this row"
            return text
        }
        return value
    }

    // A placeholder inside a longer string is filled only when the name is an Excel column.
    String result = text
    def matcher = (text =~ /\{\{\s*([^}]+?)\s*\}\}/)
    while (matcher.find()) {
        String token = matcher.group(1).trim()
        String column = findColumn(token, columns)
        if (column == null) {
            missing << "{{$token}} needs an Excel column named $token"
            continue
        }
        String value = cell(data, column, row)
        if (value == null) {
            missing << "{{$token}}: column '$column' is empty in this row"
            continue
        }
        result = result.replace(matcher.group(0), value)
    }
    return result
}

// {{columnName}} uses that column. {{DATE}} uses the JSON field name as the column.
String resolveColumn(String token, String key, List<String> columns) {
    String byToken = findColumn(token, columns)
    if (byToken != null) {
        return byToken
    }
    return (key == null) ? null : findColumn(key, columns)
}

// Matches a column to a name ignoring case, spaces, underscores and dashes.
String findColumn(String name, List<String> columns) {
    String wanted = normalizeName(name)
    return columns.find { normalizeName(it) == wanted }
}

String normalizeName(String name) {
    return (name ?: '').toLowerCase().replaceAll('[^a-z0-9]', '')
}

def buildRequest(String url, String token, String bodyJson) {
    def request = new RestRequestObjectBuilder()
        .withRestRequestMethod('POST')
        .withRestUrl(url)
        .withHttpHeaders([
            new TestObjectProperty('Content-Type', ConditionType.EQUALS, 'application/json'),
            new TestObjectProperty('Authorization', ConditionType.EQUALS, "Bearer $token")
        ])
        .withTextBodyContent(bodyJson)
        .build()

    // Never wait forever on a dead connection (0 = no limit in Katalon).
    try {
        request.setConnectionTimeout(15000)
        request.setSocketTimeout(120000)
    } catch (Throwable ignore) {
        KeywordUtil.logInfo('Could not set timeouts on this Katalon version; using defaults.')
    }
    return request
}

// A dropped connection or gateway error returns no usable response, so the call is retried
// instead of failing the row on one blip.
def sendWithRetry(String label, def request) {
    int maxAttempts = 3
    for (int attempt = 1; attempt <= maxAttempts; attempt++) {
        long started = System.currentTimeMillis()
        def response = WS.sendRequest(request, FailureHandling.OPTIONAL)
        long elapsed = System.currentTimeMillis() - started
        if ((response != null) && !(response.getStatusCode() in [502, 503, 504])) {
            KeywordUtil.logInfo("$label: attempt $attempt returned ${response.getStatusCode()} in $elapsed ms. ${describeResponse(response)}")
            return response
        }
        String outcome = (response == null) ? 'no response (connection refused or timed out)' : "status ${response.getStatusCode()}"
        KeywordUtil.logInfo("$label: attempt $attempt got $outcome after $elapsed ms")
        if (attempt < maxAttempts) {
            Thread.sleep(10000)
        }
    }
    throw new IllegalStateException("$label: no usable response after $maxAttempts attempts")
}

// Server details that help diagnose a failed call: which server answered, the server's own error
// message header, and the start of the response body. Authorization headers are never included.
String describeResponse(def response) {
    def headers = [:]
    try {
        response.getHeaderFields()?.each { k, v ->
            if (k != null) {
                headers[k.toString().toLowerCase()] = (v instanceof Collection) ? v.join(', ') : String.valueOf(v)
            }
        }
    } catch (Throwable ignore) {
        // headers not available; fall through
    }
    List<String> parts = []
    if (headers['instance-name']) {
        parts << "server=${headers['instance-name']}"
    }
    if (headers['ip']) {
        parts << "server-ip=${headers['ip']}"
    }
    if (headers['errormessage']) {
        parts << "errorMessage=${headers['errormessage']}"
    }
    if (headers['www-authenticate']) {
        parts << "www-authenticate=${headers['www-authenticate']}"
    }
    String bodyText = (response.getResponseText() ?: '').trim()
    parts << (bodyText ? "body=${bodyText.length() > 200 ? bodyText.substring(0, 200) + '...' : bodyText}" : 'body=(empty)')
    return parts.join(', ')
}

// Prints the response body (formatted when it is valid JSON, raw text otherwise).
void printBody(String label, int status, String text) {
    String pretty = text
    try {
        pretty = JsonOutput.prettyPrint(text)
    } catch (Exception ignore) {
        // not JSON; keep the raw text
    }
    println("========== [$label] RESPONSE BODY (status $status) ==========")
    println(pretty)
    println("========== [$label] END RESPONSE BODY ==========")
    KeywordUtil.logInfo("[$label] Response body:\n$pretty")
}

// Returns the parsed JSON (Map or List), or null if the text is not JSON.
def parseJson(String text) {
    try {
        return new JsonSlurper().parseText(text)
    } catch (Exception e) {
        return null
    }
}

// Walks both JSON trees and records every place they differ, with its path.
// Map keys are compared by name (order does not matter); list items are compared by position.
void diffJson(def qc, def other, String path, List<String> diffs, Set<String> ignore) {
    if ((qc instanceof Map) && (other instanceof Map)) {
        Set<String> keys = new LinkedHashSet<String>()
        keys.addAll(qc.keySet())
        keys.addAll(other.keySet())
        keys.each { key ->
            if (ignore.contains(key)) {
                return
            }
            String childPath = "$path.$key"
            if (!qc.containsKey(key)) {
                diffs << "$childPath: missing in QC, PROD has ${compact(other[key])}"
            } else if (!other.containsKey(key)) {
                diffs << "$childPath: missing in PROD, QC has ${compact(qc[key])}"
            } else {
                diffJson(qc[key], other[key], childPath, diffs, ignore)
            }
        }
    } else if ((qc instanceof List) && (other instanceof List)) {
        if (qc.size() != other.size()) {
            diffs << "$path: list size differs, QC=${qc.size()} PROD=${other.size()}"
        }
        int common = Math.min(qc.size(), other.size())
        for (int i = 0; i < common; i++) {
            diffJson(qc[i], other[i], "$path[$i]", diffs, ignore)
        }
    } else if (qc != other) {
        diffs << "$path: QC=${compact(qc)} PROD=${compact(other)}"
    }
}

String compact(def value) {
    String text = (value instanceof Map || value instanceof List) ? JsonOutput.toJson(value) : String.valueOf(value)
    return (text.length() > 200) ? text.substring(0, 200) + '...' : text
}
