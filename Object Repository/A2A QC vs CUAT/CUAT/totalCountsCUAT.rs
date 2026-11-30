<?xml version="1.0" encoding="UTF-8"?>
<WebServiceRequestEntity>
   <description></description>
   <name>totalCountsCUAT</name>
   <tag></tag>
   <elementGuidId>3153f3f7-5a55-415d-8e66-db21baafc11b</elementGuidId>
   <selectorMethod>BASIC</selectorMethod>
   <smartLocatorEnabled>false</smartLocatorEnabled>
   <useRalativeImagePath>false</useRalativeImagePath>
   <authorizationRequest>
      <authorizationInfo>
         <entry>
            <key>bearerToken</key>
            <value>${GlobalVariable.bearerTokenCUAT}</value>
         </entry>
      </authorizationInfo>
      <authorizationType>Bearer</authorizationType>
   </authorizationRequest>
   <autoUpdateContent>false</autoUpdateContent>
   <connectionTimeout>15000</connectionTimeout>
   <followRedirects>true</followRedirects>
   <httpBody></httpBody>
   <httpBodyContent>{
  &quot;text&quot;: &quot;{\n\n  \&quot;service\&quot;: \&quot;search\&quot;,\n\n  \&quot;table\&quot;: \&quot;ms\&quot;,\n\n  \&quot;loaDisplayFrom\&quot;: \&quot;fromDate\&quot;,\n\n  \&quot;loaDisplayTo\&quot;: \&quot;toDate\&quot;,\n\n  \&quot;page\&quot;: \&quot;1\&quot;,\n\n  \&quot;pageSize\&quot;: \&quot;100\&quot;,\n\n  \&quot;clientId\&quot;: \&quot;30860004\&quot;,\n\n  \&quot;drillReportingTo\&quot;: \&quot;2014-01-31\&quot;,\n\n  \&quot;drillEligibilityType\&quot;: [\n\n    \&quot;medical\&quot;,\n\n    \&quot;vision\&quot;,\n\n    \&quot;dental\&quot;\n\n  ],\n\n  \&quot;fields\&quot;: [\n\n    \&quot;providerZip\&quot;,\n\n    \&quot;providerType\&quot;\n\n  ],\n\n  \&quot;query\&quot;: {\n\n    \&quot;and\&quot;: [\n\n      {\n\n        \&quot;memberId.eq\&quot;: \&quot;1234567\&quot;\n\n      }\n\n    ]\n\n  },\n\n  \&quot;phiCSDate\&quot;: \&quot;09-01-2010\&quot;,\n\n  \&quot;phiCEDate\&quot;: \&quot;01-31-2014 \&quot;,\n\n  \&quot;printQuery\&quot;: \&quot;true\&quot;\n\n}\n &quot;,
  &quot;contentType&quot;: &quot;application/json&quot;,
  &quot;charset&quot;: &quot;UTF-8&quot;
}</httpBodyContent>
   <httpBodyType>text</httpBodyType>
   <httpHeaderProperties>
      <isSelected>true</isSelected>
      <matchCondition>equals</matchCondition>
      <name>Content-Type</name>
      <type>Main</type>
      <value>application/json</value>
      <webElementGuid>1328f98e-fd1c-49f2-a419-be15366e15fd</webElementGuid>
   </httpHeaderProperties>
   <httpHeaderProperties>
      <isSelected>true</isSelected>
      <matchCondition>equals</matchCondition>
      <name>Authorization</name>
      <type>Main</type>
      <value>Bearer ${GlobalVariable.bearerTokenCUAT}</value>
      <webElementGuid>963407a0-0145-42da-9ce9-dd4956d669fd</webElementGuid>
   </httpHeaderProperties>
   <katalonVersion>11.7.0</katalonVersion>
   <maxResponseSize>0</maxResponseSize>
   <migratedVersion>5.4.1</migratedVersion>
   <path></path>
   <restRequestMethod>POST</restRequestMethod>
   <restUrl>https://dascuat.int.cgt.us/das?clientName=crdemo&amp;ticket=random</restUrl>
   <serviceType>RESTful</serviceType>
   <soapBody></soapBody>
   <soapHeader></soapHeader>
   <soapRequestMethod></soapRequestMethod>
   <soapServiceEndpoint></soapServiceEndpoint>
   <soapServiceFunction></soapServiceFunction>
   <socketTimeout>120000</socketTimeout>
   <useServiceInfoFromWsdl>true</useServiceInfoFromWsdl>
   <verificationScript>import static org.assertj.core.api.Assertions.*

import com.kms.katalon.core.testobject.RequestObject
import com.kms.katalon.core.testobject.ResponseObject
import com.kms.katalon.core.webservice.keyword.WSBuiltInKeywords as WS
import com.kms.katalon.core.webservice.verification.WSResponseManager

import groovy.json.JsonSlurper
import internal.GlobalVariable as GlobalVariable

RequestObject request = WSResponseManager.getInstance().getCurrentRequest()

ResponseObject response = WSResponseManager.getInstance().getCurrentResponse()</verificationScript>
   <wsdlAddress></wsdlAddress>
</WebServiceRequestEntity>
