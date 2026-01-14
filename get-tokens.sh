#!/bin/sh
# Get token with sub claim for customer
CUSTOMER_TOKEN=$(wget -q -O- --post-data='grant_type=password&client_id=support-hub-client&username=customer@example.com&password=customer123' --header='Content-Type: application/x-www-form-urlencoded' 'http://keycloak:8180/realms/support-hub/protocol/openid-connect/token' | sed 's/.*"access_token":"//;s/".*//')

# Decode to get sub
PAYLOAD=$(echo "$CUSTOMER_TOKEN" | cut -d. -f2)
case $((${#PAYLOAD} % 4)) in
    2) PAYLOAD="${PAYLOAD}==" ;;
    3) PAYLOAD="${PAYLOAD}=" ;;
esac
SUB=$(echo "$PAYLOAD" | base64 -d 2>/dev/null | sed 's/.*"sub":"//;s/".*//')

# Get admin token
ADMIN_TOKEN=$(wget -q -O- --post-data='grant_type=password&client_id=support-hub-client&username=admin@example.com&password=admin123' --header='Content-Type: application/x-www-form-urlencoded' 'http://keycloak:8180/realms/support-hub/protocol/openid-connect/token' | sed 's/.*"access_token":"//;s/".*//')

# Output tokens for use from host
echo "CUSTOMER_SUB=$SUB"
echo "ADMIN_TOKEN=$ADMIN_TOKEN"
echo "CUSTOMER_TOKEN=$CUSTOMER_TOKEN"
