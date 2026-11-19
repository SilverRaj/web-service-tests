package auth

import com.kms.katalon.core.annotation.Keyword
import com.kms.katalon.core.testobject.ConditionType
import com.kms.katalon.core.testobject.RestRequestObjectBuilder
import com.kms.katalon.core.testobject.TestObjectProperty
import com.kms.katalon.core.testobject.UrlEncodedBodyParameter
import com.kms.katalon.core.util.KeywordUtil
import com.kms.katalon.core.webservice.common.ServiceRequestFactory

import internal.GlobalVariable

public class CasToken {

	private static final String CUAT_CAS_URL = 'https://login.uat.cgt.us/cas/v1/tokens'

	/**
	 * Logs in to CUAT CAS and stores the JWT on GlobalVariable.bearerTokenCUAT
	 * for this run. The value in default.glbl is not edited.
	 */
	@Keyword
	def String refreshCuatToken() {
		String hostUrl = setting('CAS_HOST_URL_CUAT', 'casHostUrlCUAT')
		String username = setting('CAS_USERNAME_CUAT', 'casUsernameCUAT')
		String password = setting('CAS_PASSWORD_CUAT', 'casPasswordCUAT')

		if (!hostUrl || !username || !password) {
			KeywordUtil.markFailedAndStop(
				'CUAT credentials are missing. Set casUsernameCUAT and casPasswordCUAT in the default profile, or export CAS_USERNAME_CUAT and CAS_PASSWORD_CUAT.')
		}

		def request = new RestRequestObjectBuilder()
				.withRestRequestMethod('POST')
				.withRestUrl(CUAT_CAS_URL)
				.withHttpHeaders([
					new TestObjectProperty('Content-Type', ConditionType.EQUALS, 'application/x-www-form-urlencoded'),
					new TestObjectProperty('Accept', ConditionType.EQUALS, 'application/json')
				])
				.withUrlEncodedBodyContent([
					new UrlEncodedBodyParameter('username', username),
					new UrlEncodedBodyParameter('password', password),
					new UrlEncodedBodyParameter('hostUrl', hostUrl)
				])
				.build()

		def response = ServiceRequestFactory.getInstance(request).send(request)
		int status = response.getStatusCode()
		String token = response.getResponseText()?.trim() ?: ''

		if (!(status in [200, 201]) || !token.startsWith('eyJ')) {
			KeywordUtil.markFailedAndStop(
				"CUAT CAS login failed with status ${status}. Check casHostUrlCUAT, casUsernameCUAT, and casPasswordCUAT.")
		}

		GlobalVariable.bearerTokenCUAT = token
		KeywordUtil.logInfo('bearerTokenCUAT was set for this run.')
		return token
	}

	private static String setting(String envName, String variableName) {
		String fromEnv = System.getenv(envName)
		if (fromEnv?.trim()) {
			return fromEnv.trim()
		}
		def fromProfile = GlobalVariable."${variableName}"
		return fromProfile == null ? '' : fromProfile.toString().replaceAll(/^'|'$/, '').trim()
	}
}
