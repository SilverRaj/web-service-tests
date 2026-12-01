import com.kms.katalon.core.testobject.ConditionType as ConditionType
import com.kms.katalon.core.testobject.RestRequestObjectBuilder as RestRequestObjectBuilder
import com.kms.katalon.core.testobject.TestObjectProperty as TestObjectProperty
import com.kms.katalon.core.testobject.UrlEncodedBodyParameter as UrlEncodedBodyParameter
import com.kms.katalon.core.util.KeywordUtil as KeywordUtil
import com.kms.katalon.core.webservice.common.ServiceRequestFactory as ServiceRequestFactory
import internal.GlobalVariable as GlobalVariable

String existingToken = GlobalVariable.bearerTokenPROD?.toString()?.trim()

if (existingToken?.startsWith('eyJ')) {
    KeywordUtil.logInfo('Reusing bearerTokenPROD already created for this execution.')
    return
}

String hostUrl = GlobalVariable.casHostUrlPROD?.toString()?.replaceAll('^\'|\'$', '')?.trim()
String username = GlobalVariable.casUsernamePROD?.toString()?.replaceAll('^\'|\'$', '')?.trim()
String password = GlobalVariable.casPasswordPROD?.toString()?.replaceAll('^\'|\'$', '')?.trim()

if (!hostUrl || !username || !password) {
    KeywordUtil.markFailedAndStop('Set casHostUrlPROD, casUsernamePROD and casPasswordPROD in Profiles > API Test, then run this test again.')
}

def login = new RestRequestObjectBuilder().withRestRequestMethod('POST').withRestUrl('https://login.cgt.us/cas/v1/tokens').withHttpHeaders(
    [new TestObjectProperty('Content-Type', ConditionType.EQUALS, 'application/x-www-form-urlencoded'), new TestObjectProperty(
        'Accept', ConditionType.EQUALS, 'application/json')]).withUrlEncodedBodyContent([new UrlEncodedBodyParameter('username',
        username), new UrlEncodedBodyParameter('password', password), new UrlEncodedBodyParameter('hostUrl', hostUrl)]).build()

def loginResponse = ServiceRequestFactory.getInstance(login).send(login)

String token = loginResponse.getResponseText()?.trim() ?: ''

if (!(loginResponse.getStatusCode() in [200, 201]) || !token.startsWith('eyJ')) {
    KeywordUtil.markFailedAndStop("PROD login failed with status ${loginResponse.getStatusCode()}.")
}

GlobalVariable.bearerTokenPROD = token

// The token is deliberately not printed.
KeywordUtil.logInfo('bearerTokenPROD created once for this execution. Later cases reuse it.')
