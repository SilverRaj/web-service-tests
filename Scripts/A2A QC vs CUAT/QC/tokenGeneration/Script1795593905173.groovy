import com.kms.katalon.core.testobject.ConditionType as ConditionType
import com.kms.katalon.core.testobject.RestRequestObjectBuilder as RestRequestObjectBuilder
import com.kms.katalon.core.testobject.TestObjectProperty as TestObjectProperty
import com.kms.katalon.core.testobject.UrlEncodedBodyParameter as UrlEncodedBodyParameter
import com.kms.katalon.core.util.KeywordUtil as KeywordUtil
import com.kms.katalon.core.webservice.common.ServiceRequestFactory as ServiceRequestFactory
import internal.GlobalVariable as GlobalVariable
import com.kms.katalon.core.webui.keyword.WebUiBuiltInKeywords as WebUI
import com.kms.katalon.core.mobile.keyword.MobileBuiltInKeywords as Mobile
import com.kms.katalon.core.cucumber.keyword.CucumberBuiltinKeywords as CucumberKW
import com.kms.katalon.core.webservice.keyword.WSBuiltInKeywords as WS
import com.kms.katalon.core.windows.keyword.WindowsBuiltinKeywords as Windows
import com.kms.katalon.core.llm.keyword.LlmKeywords as LLM
import static com.kms.katalon.core.testobject.ObjectRepository.findTestObject
import static com.kms.katalon.core.testobject.ObjectRepository.findWindowsObject
import static com.kms.katalon.core.testdata.TestDataFactory.findTestData
import static com.kms.katalon.core.testcase.TestCaseFactory.findTestCase
import static com.kms.katalon.core.checkpoint.CheckpointFactory.findCheckpoint
import com.kms.katalon.core.model.FailureHandling as FailureHandling
import com.kms.katalon.core.testcase.TestCase as TestCase
import com.kms.katalon.core.testdata.TestData as TestData
import com.kms.katalon.core.testobject.TestObject as TestObject
import com.kms.katalon.core.checkpoint.Checkpoint as Checkpoint
import org.openqa.selenium.Keys as Keys

String existingToken1 = GlobalVariable.bearerTokenQC?.toString()?.trim()

if (existingToken1?.startsWith('eyJ')) {
    KeywordUtil.logInfo('Reusing bearerTokenQC already created for this execution.')
    return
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

String token1 = loginResponse1.getResponseText()?.trim() ?: ''

if (!(loginResponse1.getStatusCode() in [200, 201]) || !(token1.startsWith('eyJ'))) {
    KeywordUtil.markFailedAndStop("QC login failed with status ${loginResponse1.getStatusCode()}.")
}

GlobalVariable.bearerTokenQC = token1

print ("JWT Token :" + token1)

KeywordUtil.logInfo('bearerTokenQC created once for this execution. Later cases reuse it.')


