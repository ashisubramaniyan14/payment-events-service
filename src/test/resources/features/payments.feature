Feature: Payment processing
  Payments are accepted over REST, published to Kafka, and risk-checked asynchronously.

  Scenario: A normal payment is approved
    When account "BDD-1" sends 120.50 USD to account "BDD-2"
    Then the API responds with status 201
    And the payment is eventually "APPROVED"

  Scenario: A payment above the amount limit is flagged for review
    When account "BDD-3" sends 25000.00 USD to account "BDD-4"
    Then the API responds with status 201
    And the payment is eventually "FLAGGED"

  Scenario: A lowercase currency code is rejected
    When account "BDD-5" sends 10.00 usd to account "BDD-6"
    Then the API responds with status 400

  Scenario: A payment to the same account is rejected
    When account "BDD-7" sends 10.00 USD to account "BDD-7"
    Then the API responds with status 422

  Scenario: Retrying with the same idempotency key does not create a duplicate
    Given account "BDD-8" sent 75.00 USD to account "BDD-9" with idempotency key "retry-key-1"
    When the same request is sent again with idempotency key "retry-key-1"
    Then the API responds with status 200
    And account "BDD-8" has exactly 1 payment
