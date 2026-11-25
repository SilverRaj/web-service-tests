import static com.kms.katalon.core.checkpoint.CheckpointFactory.findCheckpoint
import static com.kms.katalon.core.testcase.TestCaseFactory.findTestCase
import static com.kms.katalon.core.testdata.TestDataFactory.findTestData
import static com.kms.katalon.core.testobject.ObjectRepository.findTestObject
import static com.kms.katalon.core.testobject.ObjectRepository.findWindowsObject
import com.kms.katalon.core.checkpoint.Checkpoint as Checkpoint
import com.kms.katalon.core.cucumber.keyword.CucumberBuiltinKeywords as CucumberKW
import com.kms.katalon.core.llm.keyword.LlmKeywords as LLM
import com.kms.katalon.core.mobile.keyword.MobileBuiltInKeywords as Mobile
import com.kms.katalon.core.model.FailureHandling as FailureHandling
import com.kms.katalon.core.testcase.TestCase as TestCase
import com.kms.katalon.core.testdata.TestData as TestData
import com.kms.katalon.core.testng.keyword.TestNGBuiltinKeywords as TestNGKW
import com.kms.katalon.core.testobject.TestObject as TestObject
import com.kms.katalon.core.webservice.keyword.WSBuiltInKeywords as WS
import com.kms.katalon.core.webui.keyword.WebUiBuiltInKeywords as WebUI
import com.kms.katalon.core.windows.keyword.WindowsBuiltinKeywords as Windows
import internal.GlobalVariable as GlobalVariable
import org.openqa.selenium.Keys as Keys
import com.kms.katalon.core.testobject.ConditionType as ConditionType
import com.kms.katalon.core.testobject.RestRequestObjectBuilder as RestRequestObjectBuilder
import com.kms.katalon.core.testobject.TestObjectProperty as TestObjectProperty
import com.kms.katalon.core.testobject.UrlEncodedBodyParameter as UrlEncodedBodyParameter
import com.kms.katalon.core.util.KeywordUtil as KeywordUtil
import com.kms.katalon.core.webservice.common.ServiceRequestFactory as ServiceRequestFactory

String existingToken = GlobalVariable.bearerTokenCUAT.toString().trim()

if (existingToken.startsWith('eyJ')) {
    KeywordUtil.logInfo('Reusing bearerTokenCUAT already created for this execution.')

    return null
}

String hostUrl = GlobalVariable.casHostUrlCUAT.toString().replaceAll('^\'|\'$', '').trim()

String username = GlobalVariable.casUsernameCUAT.toString().replaceAll('^\'|\'$', '').trim()

String password = GlobalVariable.casPasswordCUAT.toString().replaceAll('^\'|\'$', '').trim()

if ((!(hostUrl) || !(username)) || !(password)) {
    KeywordUtil.markFailedAndStop('Set casUsernameCUAT and casPasswordCUAT in Profiles > default, then run this test again.')
}

def login = new RestRequestObjectBuilder().withRestRequestMethod('POST').withRestUrl('https://login.uat.cgt.us/cas/v1/tokens').withHttpHeaders(
    [new TestObjectProperty('Content-Type', ConditionType.EQUALS, 'application/x-www-form-urlencoded'), new TestObjectProperty(
        'Accept', ConditionType.EQUALS, 'application/json')]).withUrlEncodedBodyContent([new UrlEncodedBodyParameter('username', 
        username), new UrlEncodedBodyParameter('password', password), new UrlEncodedBodyParameter('hostUrl', hostUrl)]).build()

def loginResponse = ServiceRequestFactory.getInstance(login).send(login)

String token = loginResponse.getResponseText().trim() ?: ''

if (!(loginResponse.getStatusCode() in [200, 201]) || !(token.startsWith('eyJ'))) {
    KeywordUtil.markFailedAndStop("CUAT login failed with status $loginResponse.getStatusCode().")
}

GlobalVariable.bearerTokenCUAT = token

print('JWT Token :' + token)

KeywordUtil.logInfo('bearerTokenCUAT created once for this execution. Later cases reuse it.')

responseCUAT = WS.sendRequest(findTestObject('A2A QC vs CUAT/CUAT/totalCountsCUAT'))

println('Status Code: ' + responseCUAT.getStatusCode())

println('Response Body: ' + responseCUAT.getResponseText())

//CUAT part ends here...


//QC starts here...
String existingToken1 = GlobalVariable.bearerTokenQC.toString().trim()

if (existingToken1.startsWith('eyJ')) {
    KeywordUtil.logInfo('Reusing bearerTokenQC already created for this execution.')

    return null
}

String hostUrl1 = GlobalVariable.casHostUrlQC.toString().replaceAll('^\'|\'$', '').trim()

String username1 = GlobalVariable.casUsernameQC.toString().replaceAll('^\'|\'$', '').trim()

String password1 = GlobalVariable.casPasswordQC.toString().replaceAll('^\'|\'$', '').trim()

if ((!(hostUrl1) || !(username1)) || !(password1)) {
    KeywordUtil.markFailedAndStop('Set casUsernameQC and casPasswordQC in Profiles > default, then run this test again.')
}

def login1 = new RestRequestObjectBuilder().withRestRequestMethod('POST').withRestUrl('https://login.qc.cgt.us/cas/v1/tokens').withHttpHeaders(
    [new TestObjectProperty('Content-Type', ConditionType.EQUALS, 'application/x-www-form-urlencoded'), new TestObjectProperty(
        'Accept', ConditionType.EQUALS, 'application/json')]).withUrlEncodedBodyContent([new UrlEncodedBodyParameter('username', 
        username1), new UrlEncodedBodyParameter('password', password1), new UrlEncodedBodyParameter('hostUrl', hostUrl1)]).build()

def loginResponse1 = ServiceRequestFactory.getInstance(login1).send(login1)

String token1 = loginResponse1.getResponseText().trim() ?: ''

if (!(loginResponse1.getStatusCode() in [200, 201]) || !(token1.startsWith('eyJ'))) {
    KeywordUtil.markFailedAndStop("QC login failed with status $loginResponse1.getStatusCode().")
}

GlobalVariable.bearerTokenQC = token1

print('JWT Token :' + token1)

KeywordUtil.logInfo('bearerTokenQC created once for this execution. Later cases reuse it.')

responseQC = WS.sendRequest(findTestObject('A2A QC vs CUAT/QC/totalCountsQC'))

println('Status Code: ' + responseQC.getStatusCode())

println('Response Body: ' + responseQC.getResponseText())

WebUI.verifyEqual(responseQC.getStatusCode(), responseCUAT.getStatusCode())
def jsonQC = new groovy.json.JsonSlurper().parseText(responseQC.getResponseText())

def jsonCUAT = new groovy.json.JsonSlurper().parseText(responseCUAT.getResponseText())

println('QC totalCounts: ' + jsonQC.summary.totalCounts)

println('CUAT totalCounts: ' + jsonCUAT.summary.totalCounts)

WebUI.verifyEqual(jsonQC.summary.totalCounts, jsonCUAT.summary.totalCounts)

//QC ends here...
